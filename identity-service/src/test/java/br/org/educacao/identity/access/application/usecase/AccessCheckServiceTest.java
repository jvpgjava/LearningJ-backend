package br.org.educacao.identity.access.application.usecase;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.application.port.out.GrantRepository;
import br.org.educacao.identity.access.application.port.out.RoleRepository;
import br.org.educacao.identity.access.domain.model.AccessDecision;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.Role;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccessCheckServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID COURSE_ID = UUID.randomUUID();

    @Mock
    GrantRepository grants;

    @Mock
    RoleRepository roles;

    @Mock
    UserProfileRepository profiles;

    private AccessCheckService service() {
        return new AccessCheckService(grants, roles, profiles, CLOCK);
    }

    private UserProfile activeProfile() {
        return new UserProfile(USER_ID, "https://idp.test", "sub", "Ana", ProfileStatus.ACTIVE, 5);
    }

    @Test
    void usuarioDesconhecidoNegado() {
        when(profiles.findById(USER_ID)).thenReturn(Optional.empty());
        AccessDecision decision = service().check(USER_ID, "course:edit", ScopeType.COURSE, COURSE_ID);
        assertFalse(decision.allowed());
    }

    @Test
    void contaSuspensaNegadaMesmoComGrant() {
        when(profiles.findById(USER_ID)).thenReturn(Optional.of(
                new UserProfile(USER_ID, "https://idp.test", "sub", "Ana", ProfileStatus.SUSPENDED)));
        AccessDecision decision = service().check(USER_ID, "course:edit", ScopeType.COURSE, COURSE_ID);
        assertFalse(decision.allowed());
    }

    @Test
    void grantAtivoConcedeComRevisao() {
        when(profiles.findById(USER_ID)).thenReturn(Optional.of(activeProfile()));
        when(grants.findByUserId(USER_ID)).thenReturn(List.of(
                new Grant(UUID.randomUUID(), USER_ID, "TEACHER", ScopeType.COURSE, COURSE_ID,
                        NOW.minusSeconds(60), null, null, UUID.randomUUID())));
        when(roles.findAll()).thenReturn(List.of(
                new Role("TEACHER", "Professor", 30, Set.of("course:edit"))));
        AccessDecision decision = service().check(USER_ID, "course:edit", ScopeType.COURSE, COURSE_ID);
        assertTrue(decision.allowed());
        assertTrue(decision.revision() == 5);
    }

    @Test
    void grantExpiradoNegado() {
        when(profiles.findById(USER_ID)).thenReturn(Optional.of(activeProfile()));
        when(grants.findByUserId(USER_ID)).thenReturn(List.of(
                new Grant(UUID.randomUUID(), USER_ID, "TEACHER", ScopeType.GLOBAL, null,
                        NOW.minusSeconds(7200), NOW.minusSeconds(60), null, UUID.randomUUID())));
        when(roles.findAll()).thenReturn(List.of(
                new Role("TEACHER", "Professor", 30, Set.of("course:edit"))));
        assertFalse(service().check(USER_ID, "course:edit", ScopeType.GLOBAL, null).allowed());
    }
}

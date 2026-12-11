package br.org.educacao.identity.audit.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.access.application.port.out.GrantRepository;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.audit.application.port.out.AuditRepository;
import br.org.educacao.identity.creator.application.port.out.CreatorApplicationRepository;
import br.org.educacao.identity.organization.application.port.out.MembershipRepository;
import br.org.educacao.identity.organization.domain.model.Membership;
import br.org.educacao.identity.organization.domain.model.MembershipStatus;
import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PrivacyServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final UUID ADMIN = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();

    @Mock
    UserProfileRepository profiles;

    @Mock
    GrantRepository grants;

    @Mock
    MembershipRepository memberships;

    @Mock
    CreatorApplicationRepository applications;

    @Mock
    AuditRepository auditRepository;

    @Mock
    AuthorizationService authorization;

    private PrivacyService service() {
        return new PrivacyService(profiles, grants, memberships, applications,
                auditRepository, authorization, CLOCK);
    }

    private UserProfile activeProfile() {
        return new UserProfile(USER, "https://idp.test", "sub", "Ana", ProfileStatus.ACTIVE);
    }

    @Test
    void suspensaoBloqueiaContaEAudita() {
        when(profiles.findById(USER)).thenReturn(Optional.of(activeProfile()));
        when(profiles.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UserProfile suspended = service().suspend(ADMIN, USER);

        assertEquals(ProfileStatus.SUSPENDED, suspended.status());
        verify(authorization).require(ADMIN, "user:manage", "GLOBAL", null);
        verify(auditRepository).save(any());
    }

    @Test
    void exclusaoRevogaGrantsRemoveMembershipsEAnonimiza() {
        Grant grant = new Grant(UUID.randomUUID(), USER, "TEACHER", ScopeType.GLOBAL, null,
                NOW.minusSeconds(60), null, null, ADMIN);
        Membership membership = new Membership(UUID.randomUUID(), UUID.randomUUID(), USER,
                "MEMBER", MembershipStatus.ACTIVE);
        when(profiles.findById(USER)).thenReturn(Optional.of(activeProfile()));
        when(grants.findByUserId(USER)).thenReturn(List.of(grant));
        when(grants.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(memberships.findByUserId(USER)).thenReturn(List.of(membership));
        when(memberships.save(any())).thenAnswer(inv -> inv.getArgument(0));
        ArgumentCaptor<UserProfile> captor = ArgumentCaptor.forClass(UserProfile.class);
        when(profiles.save(captor.capture())).thenAnswer(inv -> inv.getArgument(0));

        service().erase(ADMIN, USER);

        assertTrue(captor.getValue().isDeleted());
        assertEquals("Usuário removido", captor.getValue().displayName());
        ArgumentCaptor<Grant> grantCaptor = ArgumentCaptor.forClass(Grant.class);
        verify(grants).save(grantCaptor.capture());
        assertTrue(grantCaptor.getValue().isRevoked());
        ArgumentCaptor<Membership> membershipCaptor = ArgumentCaptor.forClass(Membership.class);
        verify(memberships).save(membershipCaptor.capture());
        assertEquals(MembershipStatus.REMOVED, membershipCaptor.getValue().status());
        verify(profiles).incrementAccessRevision(USER);
    }
}

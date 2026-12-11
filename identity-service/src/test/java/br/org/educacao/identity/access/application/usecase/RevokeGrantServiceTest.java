package br.org.educacao.identity.access.application.usecase;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.application.port.out.GrantRepository;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.application.port.out.AuditPort;
import br.org.educacao.identity.shared.application.port.out.OutboxPort;
import br.org.educacao.identity.shared.domain.exception.ForbiddenException;
import br.org.educacao.identity.shared.domain.exception.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RevokeGrantServiceTest {

    @Mock
    GrantRepository grants;

    @Mock
    UserProfileRepository profiles;

    @Mock
    AuthorizationServiceImpl authorization;

    @Mock
    OutboxPort outbox;

    @Mock
    AuditPort audit;

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private RevokeGrantService service;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        service = new RevokeGrantService(grants, profiles, authorization, outbox, audit, CLOCK);
    }

    private Grant grant() {
        return new Grant(UUID.randomUUID(), UUID.randomUUID(), "TEACHER", ScopeType.COURSE,
                UUID.randomUUID(), NOW.minusSeconds(60), null, null, UUID.randomUUID());
    }

    @Test
    void revokeRevogaPublicaEAudita() {
        Grant g = grant();
        UUID grantorId = UUID.randomUUID();
        UserProfile target = new UserProfile(g.userId(), "https://idp.test", "sub-1", "Ana",
                ProfileStatus.ACTIVE, 3);
        when(grants.findById(g.id())).thenReturn(Optional.of(g));
        when(authorization.isAllowed(grantorId, "role:assign", "COURSE", g.scopeId()))
                .thenReturn(true);
        when(grants.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(profiles.findById(g.userId())).thenReturn(Optional.of(target));

        service.revoke(grantorId, g.id());

        verify(grants).save(any());
        verify(profiles).incrementAccessRevision(target.id());
        verify(audit).record(any());
        verify(outbox).publish(any(), any(), any(), any(), any());
    }

    @Test
    void revokeGrantAusenteLancaNotFound() {
        UUID id = UUID.randomUUID();
        when(grants.findById(id)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.revoke(UUID.randomUUID(), id));
    }

    @Test
    void revokeSemPermissaoLancaForbidden() {
        Grant g = grant();
        UUID grantorId = UUID.randomUUID();
        when(grants.findById(g.id())).thenReturn(Optional.of(g));
        when(authorization.isAllowed(grantorId, "role:assign", "COURSE", g.scopeId()))
                .thenReturn(false);

        assertThrows(ForbiddenException.class, () -> service.revoke(grantorId, g.id()));
    }

    @Test
    void revokeJaRevogadoNaoFazNada() {
        Grant g = grant().revoke(NOW.minusSeconds(10));
        UUID grantorId = UUID.randomUUID();
        when(grants.findById(g.id())).thenReturn(Optional.of(g));
        when(authorization.isAllowed(grantorId, "role:assign", "COURSE", g.scopeId()))
                .thenReturn(true);

        service.revoke(grantorId, g.id());

        verify(grants, never()).save(any());
        verify(outbox, never()).publish(any(), any(), any(), any(), any());
    }

    @Test
    void revokeSemPerfilAlvoNaoPublica() {
        Grant g = grant();
        UUID grantorId = UUID.randomUUID();
        when(grants.findById(g.id())).thenReturn(Optional.of(g));
        when(authorization.isAllowed(grantorId, "role:assign", "COURSE", g.scopeId()))
                .thenReturn(true);
        when(grants.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(profiles.findById(g.userId())).thenReturn(Optional.empty());

        service.revoke(grantorId, g.id());

        verify(grants).save(any());
        verify(outbox, never()).publish(any(), any(), any(), any(), any());
    }
}

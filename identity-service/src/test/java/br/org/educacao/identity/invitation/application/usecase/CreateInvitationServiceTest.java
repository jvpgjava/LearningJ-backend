package br.org.educacao.identity.invitation.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.invitation.application.port.out.InvitationRepository;
import br.org.educacao.identity.invitation.domain.model.Invitation;
import br.org.educacao.identity.organization.application.port.out.MembershipRepository;
import br.org.educacao.identity.organization.domain.model.Membership;
import br.org.educacao.identity.organization.domain.model.MembershipStatus;
import br.org.educacao.identity.shared.domain.exception.ForbiddenException;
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
class CreateInvitationServiceTest {

    @Mock
    InvitationRepository invitations;

    @Mock
    MembershipRepository memberships;

    @Mock
    AuthorizationService authorization;

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private CreateInvitationService service;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        service = new CreateInvitationService(invitations, memberships, authorization, CLOCK);
    }

    @Test
    void createComoOrgAdminGeraToken() {
        UUID managerId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        Membership admin = new Membership(UUID.randomUUID(), orgId, managerId,
                "ORGANIZATION_ADMIN", MembershipStatus.ACTIVE);
        when(memberships.findActive(orgId, managerId)).thenReturn(Optional.of(admin));
        when(invitations.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var created = service.create(managerId, orgId, "MEMBER");

        assertNotNull(created.token());
        assertTrue(created.token().length() >= 32);
        assertEquals(NOW.plusSeconds(7 * 24 * 3600), created.invitation().expiresAt());
    }

    @Test
    void createComPermissaoGlobalFunciona() {
        UUID managerId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        when(memberships.findActive(orgId, managerId)).thenReturn(Optional.empty());
        when(authorization.isAllowed(managerId, "invitation:manage", "ORGANIZATION", orgId))
                .thenReturn(true);
        when(invitations.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var created = service.create(managerId, orgId, "MEMBER");

        assertNotNull(created.invitation());
    }

    @Test
    void createSemPermissaoLancaForbidden() {
        UUID managerId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        when(memberships.findActive(orgId, managerId)).thenReturn(Optional.empty());
        when(authorization.isAllowed(managerId, "invitation:manage", "ORGANIZATION", orgId))
                .thenReturn(false);

        assertThrows(ForbiddenException.class, () -> service.create(managerId, orgId, "MEMBER"));
    }
}

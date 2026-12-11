package br.org.educacao.identity.invitation.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.application.port.in.SystemGrantUseCase;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.invitation.application.port.out.InvitationRepository;
import br.org.educacao.identity.invitation.domain.model.Invitation;
import br.org.educacao.identity.organization.application.port.out.MembershipRepository;
import br.org.educacao.identity.organization.domain.model.Membership;
import br.org.educacao.identity.organization.domain.model.MembershipStatus;
import br.org.educacao.identity.shared.domain.exception.ConflictException;
import br.org.educacao.identity.shared.domain.exception.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AcceptInvitationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final UUID ORG = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();
    private static final String TOKEN = "token-valido-123";

    @Mock
    InvitationRepository invitations;

    @Mock
    MembershipRepository memberships;

    @Mock
    SystemGrantUseCase systemGrant;

    private Invitation invitation(Instant expiresAt, Instant acceptedAt) {
        return new Invitation(UUID.randomUUID(), ORG, "TEACHER",
                Invitation.hashToken(TOKEN), expiresAt, acceptedAt, null, UUID.randomUUID());
    }

    private AcceptInvitationService service() {
        return new AcceptInvitationService(invitations, memberships, systemGrant, CLOCK);
    }

    @Test
    void aceiteCriaMembershipEConcedePapel() {
        when(invitations.findByTokenHash(Invitation.hashToken(TOKEN)))
                .thenReturn(Optional.of(invitation(NOW.plusSeconds(3600), null)));
        when(invitations.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(memberships.findActive(ORG, USER)).thenReturn(Optional.empty());
        when(memberships.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Membership membership = service().accept(USER, TOKEN);

        assertEquals(ORG, membership.organizationId());
        assertEquals(MembershipStatus.ACTIVE, membership.status());
        verify(systemGrant).grant(USER, USER, "TEACHER", ScopeType.ORGANIZATION, ORG, NOW, null);
    }

    @Test
    void conviteReutilizadoNegado() {
        Invitation used = invitation(NOW.plusSeconds(3600), NOW.minusSeconds(10));
        when(invitations.findByTokenHash(Invitation.hashToken(TOKEN)))
                .thenReturn(Optional.of(used));
        assertThrows(ConflictException.class, () -> service().accept(USER, TOKEN));
    }

    @Test
    void conviteExpiradoNegado() {
        when(invitations.findByTokenHash(Invitation.hashToken(TOKEN)))
                .thenReturn(Optional.of(invitation(NOW.minusSeconds(1), null)));
        assertThrows(ConflictException.class, () -> service().accept(USER, TOKEN));
    }

    @Test
    void tokenDesconhecidoNaoDenunciaExistencia() {
        when(invitations.findByTokenHash(Invitation.hashToken(TOKEN)))
                .thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service().accept(USER, TOKEN));
    }
}

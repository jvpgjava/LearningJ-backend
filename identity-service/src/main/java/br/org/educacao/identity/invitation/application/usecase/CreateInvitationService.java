package br.org.educacao.identity.invitation.application.usecase;

import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.invitation.application.port.out.InvitationRepository;
import br.org.educacao.identity.invitation.domain.model.Invitation;
import br.org.educacao.identity.organization.application.port.out.MembershipRepository;
import br.org.educacao.identity.shared.domain.exception.ForbiddenException;
import br.org.educacao.identity.shared.domain.exception.NotFoundException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CreateInvitationService {

    private static final Duration INVITATION_TTL = Duration.ofDays(7);

    private final InvitationRepository invitations;
    private final MembershipRepository memberships;
    private final AuthorizationService authorization;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public CreateInvitationService(InvitationRepository invitations,
                                   MembershipRepository memberships,
                                   AuthorizationService authorization, Clock clock) {
        this.invitations = invitations;
        this.memberships = memberships;
        this.authorization = authorization;
        this.clock = clock;
    }

    @Transactional
    public CreatedInvitation create(UUID managerId, UUID organizationId, String invitedRole) {
        boolean isOrgAdmin = memberships.findActive(organizationId, managerId)
                .map(m -> "ORGANIZATION_ADMIN".equals(m.role()))
                .orElse(false);
        boolean canManage = authorization.isAllowed(managerId, "invitation:manage",
                "ORGANIZATION", organizationId);
        if (!isOrgAdmin && !canManage) {
            throw new ForbiddenException("somente gestor da organização convida");
        }
        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        Instant now = clock.instant();
        Invitation invitation = invitations.save(new Invitation(UUID.randomUUID(), organizationId,
                invitedRole, Invitation.hashToken(token), now.plus(INVITATION_TTL),
                null, null, managerId));
        return new CreatedInvitation(invitation, token);
    }

    public record CreatedInvitation(Invitation invitation, String token) {
    }
}

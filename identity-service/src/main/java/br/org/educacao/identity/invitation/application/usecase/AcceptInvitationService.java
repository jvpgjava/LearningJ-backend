package br.org.educacao.identity.invitation.application.usecase;

import br.org.educacao.identity.access.application.port.in.SystemGrantUseCase;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.invitation.application.port.out.InvitationRepository;
import br.org.educacao.identity.invitation.domain.model.Invitation;
import br.org.educacao.identity.organization.application.port.out.MembershipRepository;
import br.org.educacao.identity.organization.domain.model.Membership;
import br.org.educacao.identity.organization.domain.model.MembershipStatus;
import br.org.educacao.identity.shared.domain.exception.NotFoundException;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AcceptInvitationService {

    private final InvitationRepository invitations;
    private final MembershipRepository memberships;
    private final SystemGrantUseCase systemGrant;
    private final Clock clock;

    public AcceptInvitationService(InvitationRepository invitations,
                                   MembershipRepository memberships,
                                   SystemGrantUseCase systemGrant, Clock clock) {
        this.invitations = invitations;
        this.memberships = memberships;
        this.systemGrant = systemGrant;
        this.clock = clock;
    }

    @Transactional
    public Membership accept(UUID userId, String token) {
        Invitation invitation = invitations.findByTokenHash(Invitation.hashToken(token))
                .orElseThrow(() -> new NotFoundException("convite não encontrado"));
        if (!Invitation.matchesToken(token, invitation.tokenHash())) {
            throw new NotFoundException("convite não encontrado");
        }
        Invitation accepted = invitations.save(invitation.accept(clock.instant()));
        Membership membership = memberships.findActive(accepted.organizationId(), userId)
                .orElseGet(() -> memberships.save(new Membership(UUID.randomUUID(),
                        accepted.organizationId(), userId, "MEMBER", MembershipStatus.ACTIVE)));
        systemGrant.grant(userId, userId, accepted.invitedRole(), ScopeType.ORGANIZATION,
                accepted.organizationId(), clock.instant(), null);
        return membership;
    }
}

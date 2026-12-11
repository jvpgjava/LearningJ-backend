package br.org.educacao.identity.invitation.adapters.out.persistence;

import br.org.educacao.identity.invitation.adapters.out.persistence.entity.InvitationEntity;
import br.org.educacao.identity.invitation.adapters.out.persistence.repository.InvitationJpaRepository;
import br.org.educacao.identity.invitation.application.port.out.InvitationRepository;
import br.org.educacao.identity.invitation.domain.model.Invitation;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class InvitationRepositoryAdapter implements InvitationRepository {

    private final InvitationJpaRepository jpa;

    public InvitationRepositoryAdapter(InvitationJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Invitation> findByTokenHash(String tokenHash) {
        return jpa.findByTokenHash(tokenHash).map(this::toDomain);
    }

    @Override
    public Invitation save(Invitation invitation) {
        InvitationEntity entity = jpa.findById(invitation.id())
                .orElseGet(() -> new InvitationEntity(invitation.id(), invitation.organizationId(),
                        invitation.invitedRole(), invitation.tokenHash(), invitation.expiresAt(),
                        invitation.acceptedAt(), invitation.revokedAt(), invitation.createdBy()));
        entity.setAcceptedAt(invitation.acceptedAt());
        entity.setRevokedAt(invitation.revokedAt());
        return toDomain(jpa.save(entity));
    }

    private Invitation toDomain(InvitationEntity entity) {
        return new Invitation(entity.getId(), entity.getOrganizationId(), entity.getInvitedRole(),
                entity.getTokenHash(), entity.getExpiresAt(), entity.getAcceptedAt(),
                entity.getRevokedAt(), entity.getCreatedBy());
    }
}

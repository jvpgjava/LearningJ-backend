package br.org.educacao.identity.organization.adapters.out.persistence;

import br.org.educacao.identity.organization.adapters.out.persistence.entity.MembershipEntity;
import br.org.educacao.identity.organization.adapters.out.persistence.repository.MembershipJpaRepository;
import br.org.educacao.identity.organization.application.port.out.MembershipRepository;
import br.org.educacao.identity.organization.domain.model.Membership;
import br.org.educacao.identity.organization.domain.model.MembershipStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class MembershipRepositoryAdapter implements MembershipRepository {

    private final MembershipJpaRepository jpa;

    public MembershipRepositoryAdapter(MembershipJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Membership> findActive(UUID organizationId, UUID userId) {
        return jpa.findByOrganizationIdAndUserIdAndStatus(organizationId, userId, MembershipStatus.ACTIVE)
                .map(this::toDomain);
    }

    @Override
    public List<Membership> findByUserId(UUID userId) {
        return jpa.findByUserId(userId).stream().map(this::toDomain).toList();
    }

    @Override
    public Membership save(Membership membership) {
        MembershipEntity entity = jpa.findById(membership.id())
                .orElseGet(() -> new MembershipEntity(membership.id(), membership.organizationId(),
                        membership.userId(), membership.role(), membership.status()));
        entity.setRole(membership.role());
        entity.setStatus(membership.status());
        return toDomain(jpa.save(entity));
    }

    private Membership toDomain(MembershipEntity entity) {
        return new Membership(entity.getId(), entity.getOrganizationId(), entity.getUserId(),
                entity.getRole(), entity.getStatus());
    }
}

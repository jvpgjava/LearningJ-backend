package br.org.educacao.identity.organization.adapters.out.persistence.repository;

import br.org.educacao.identity.organization.adapters.out.persistence.entity.MembershipEntity;
import br.org.educacao.identity.organization.domain.model.MembershipStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MembershipJpaRepository extends JpaRepository<MembershipEntity, UUID> {

    Optional<MembershipEntity> findByOrganizationIdAndUserIdAndStatus(
            UUID organizationId, UUID userId, MembershipStatus status);

    List<MembershipEntity> findByUserId(UUID userId);
}

package br.org.educacao.identity.organization.adapters.out.persistence.repository;

import br.org.educacao.identity.organization.adapters.out.persistence.entity.OrganizationEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationJpaRepository extends JpaRepository<OrganizationEntity, UUID> {

    Optional<OrganizationEntity> findBySlug(String slug);
}

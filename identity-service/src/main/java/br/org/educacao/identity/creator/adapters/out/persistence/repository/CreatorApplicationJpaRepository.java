package br.org.educacao.identity.creator.adapters.out.persistence.repository;

import br.org.educacao.identity.creator.adapters.out.persistence.entity.CreatorApplicationEntity;
import br.org.educacao.identity.creator.domain.model.ApplicationStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CreatorApplicationJpaRepository extends JpaRepository<CreatorApplicationEntity, UUID> {

    Optional<CreatorApplicationEntity> findByUserIdAndRequestedRoleAndStatus(
            UUID userId, String requestedRole, ApplicationStatus status);

    List<CreatorApplicationEntity> findByStatusOrderByCreatedAtAsc(
            ApplicationStatus status, Pageable pageable);

    List<CreatorApplicationEntity> findByUserIdOrderByCreatedAtDesc(UUID userId);
}

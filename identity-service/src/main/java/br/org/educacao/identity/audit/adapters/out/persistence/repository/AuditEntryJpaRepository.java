package br.org.educacao.identity.audit.adapters.out.persistence.repository;

import br.org.educacao.identity.audit.adapters.out.persistence.entity.AuditEntryEntity;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditEntryJpaRepository extends JpaRepository<AuditEntryEntity, UUID> {

    @Query("SELECT a FROM AuditEntryEntity a WHERE (:actorId IS NULL OR a.actorId = :actorId) "
            + "AND (:action IS NULL OR a.action = :action) ORDER BY a.occurredAt DESC")
    Page<AuditEntryEntity> findFiltered(@Param("actorId") UUID actorId,
                                        @Param("action") String action,
                                        Pageable pageable);
}

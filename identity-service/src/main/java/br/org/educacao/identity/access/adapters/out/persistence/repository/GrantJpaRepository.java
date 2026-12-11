package br.org.educacao.identity.access.adapters.out.persistence.repository;

import br.org.educacao.identity.access.adapters.out.persistence.entity.GrantEntity;
import br.org.educacao.identity.access.domain.model.ScopeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GrantJpaRepository extends JpaRepository<GrantEntity, UUID> {

    List<GrantEntity> findByUserId(UUID userId);

    @Query("SELECT g FROM GrantEntity g JOIN RoleEntity r ON r.id = g.roleId "
            + "WHERE g.userId = :userId AND r.code = :roleCode AND g.scopeType = :scopeType "
            + "AND (g.scopeId = :scopeId OR (g.scopeId IS NULL AND :scopeId IS NULL)) "
            + "AND g.revokedAt IS NULL")
    Optional<GrantEntity> findActive(@Param("userId") UUID userId,
                                     @Param("roleCode") String roleCode,
                                     @Param("scopeType") ScopeType scopeType,
                                     @Param("scopeId") UUID scopeId);
}

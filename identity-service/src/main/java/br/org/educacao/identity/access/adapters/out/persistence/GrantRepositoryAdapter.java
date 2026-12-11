package br.org.educacao.identity.access.adapters.out.persistence;

import br.org.educacao.identity.access.adapters.out.persistence.entity.GrantEntity;
import br.org.educacao.identity.access.adapters.out.persistence.entity.RoleEntity;
import br.org.educacao.identity.access.adapters.out.persistence.repository.GrantJpaRepository;
import br.org.educacao.identity.access.adapters.out.persistence.repository.RoleJpaRepository;
import br.org.educacao.identity.access.application.port.out.GrantRepository;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.ScopeType;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class GrantRepositoryAdapter implements GrantRepository {

    private final GrantJpaRepository jpa;
    private final RoleJpaRepository roles;

    public GrantRepositoryAdapter(GrantJpaRepository jpa, RoleJpaRepository roles) {
        this.jpa = jpa;
        this.roles = roles;
    }

    @Override
    public Optional<Grant> findById(UUID id) {
        return jpa.findById(id).map(e -> toDomain(e, roleCodes()));
    }

    @Override
    public List<Grant> findByUserId(UUID userId) {
        Map<UUID, String> codes = roleCodes();
        return jpa.findByUserId(userId).stream().map(e -> toDomain(e, codes)).toList();
    }

    @Override
    public Optional<Grant> findActive(UUID userId, String roleCode, ScopeType scopeType, UUID scopeId) {
        return jpa.findActive(userId, roleCode, scopeType, scopeId)
                .map(e -> toDomain(e, roleCodes()));
    }

    @Override
    public Grant save(Grant grant) {
        RoleEntity role = roles.findByCode(grant.roleCode())
                .orElseThrow(() -> new IllegalArgumentException("role desconhecida"));
        GrantEntity entity = jpa.findById(grant.id())
                .orElseGet(() -> new GrantEntity(grant.id(), grant.userId(), role.getId(),
                        grant.scopeType(), grant.scopeId(), grant.startsAt(), grant.expiresAt(),
                        grant.revokedAt(), grant.grantedBy()));
        entity.setRevokedAt(grant.revokedAt());
        return toDomain(jpa.save(entity), roleCodes());
    }

    private Map<UUID, String> roleCodes() {
        return roles.findAll().stream()
                .collect(Collectors.toMap(RoleEntity::getId, RoleEntity::getCode));
    }

    private Grant toDomain(GrantEntity entity, Map<UUID, String> codes) {
        String roleCode = codes.get(entity.getRoleId());
        if (roleCode == null) {
            throw new IllegalStateException("grant referencia role inexistente");
        }
        return new Grant(entity.getId(), entity.getUserId(), roleCode, entity.getScopeType(),
                entity.getScopeId(), entity.getStartsAt(), entity.getExpiresAt(),
                entity.getRevokedAt(), entity.getGrantedBy());
    }
}

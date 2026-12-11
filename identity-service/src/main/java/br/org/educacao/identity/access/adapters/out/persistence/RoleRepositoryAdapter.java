package br.org.educacao.identity.access.adapters.out.persistence;

import br.org.educacao.identity.access.adapters.out.persistence.entity.RoleEntity;
import br.org.educacao.identity.access.adapters.out.persistence.repository.RoleJpaRepository;
import br.org.educacao.identity.access.application.port.out.RoleRepository;
import br.org.educacao.identity.access.domain.model.Role;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class RoleRepositoryAdapter implements RoleRepository {

    private final RoleJpaRepository jpa;

    public RoleRepositoryAdapter(RoleJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Role> findByCode(String code) {
        return jpa.findByCode(code).map(this::toDomain);
    }

    @Override
    public List<Role> findAll() {
        return jpa.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public Role save(Role role) {
        RoleEntity entity = jpa.findByCode(role.code())
                .orElseGet(() -> new RoleEntity(UUID.randomUUID(), role.code(),
                        role.description(), role.rank(), role.permissions()));
        entity.setDescription(role.description());
        entity.setRank(role.rank());
        entity.setPermissions(role.permissions());
        return toDomain(jpa.save(entity));
    }

    private Role toDomain(RoleEntity entity) {
        return new Role(entity.getCode(), entity.getDescription(), entity.getRank(),
                entity.getPermissions());
    }
}

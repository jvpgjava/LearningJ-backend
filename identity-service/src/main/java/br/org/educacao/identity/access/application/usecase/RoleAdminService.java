package br.org.educacao.identity.access.application.usecase;

import br.org.educacao.identity.access.application.port.in.RoleAdminUseCase;
import br.org.educacao.identity.access.application.port.out.RoleRepository;
import br.org.educacao.identity.access.domain.model.Role;
import br.org.educacao.identity.shared.domain.exception.ConflictException;
import br.org.educacao.identity.shared.domain.exception.NotFoundException;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RoleAdminService implements RoleAdminUseCase {

    private final RoleRepository roles;

    public RoleAdminService(RoleRepository roles) {
        this.roles = roles;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Role> list() {
        return roles.findAll();
    }

    @Override
    @Transactional
    public Role create(String code, String description, int rank, Set<String> permissions) {
        if (roles.findByCode(code).isPresent()) {
            throw new ConflictException("role já existe");
        }
        return roles.save(new Role(code, description, rank, Set.copyOf(permissions)));
    }

    @Override
    @Transactional
    public Role update(String code, String description, int rank, Set<String> permissions) {
        roles.findByCode(code).orElseThrow(() -> new NotFoundException("role não encontrada"));
        return roles.save(new Role(code, description, rank, Set.copyOf(permissions)));
    }
}

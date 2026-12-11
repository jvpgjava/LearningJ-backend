package br.org.educacao.identity.access.application.port.out;

import br.org.educacao.identity.access.domain.model.Role;
import java.util.List;
import java.util.Optional;

public interface RoleRepository {

    Optional<Role> findByCode(String code);

    List<Role> findAll();

    Role save(Role role);
}

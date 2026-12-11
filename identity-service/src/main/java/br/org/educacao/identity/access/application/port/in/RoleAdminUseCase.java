package br.org.educacao.identity.access.application.port.in;

import br.org.educacao.identity.access.domain.model.Role;
import java.util.List;
import java.util.Set;

public interface RoleAdminUseCase {

    List<Role> list();

    Role create(String code, String description, int rank, Set<String> permissions);

    Role update(String code, String description, int rank, Set<String> permissions);
}

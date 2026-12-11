package br.org.educacao.identity.access.adapters.in.web.v1.dto.response;

import br.org.educacao.identity.access.domain.model.Role;
import java.util.Set;

public record RoleResponse(String code, String description, int rank, Set<String> permissions) {

    public static RoleResponse from(Role role) {
        return new RoleResponse(role.code(), role.description(), role.rank(), role.permissions());
    }
}

package br.org.educacao.identity.access.domain.model;

import java.util.Objects;
import java.util.Set;

public record Role(String code, String description, int rank, Set<String> permissions) {

    public Role {
        if (code == null || code.isBlank() || code.length() > 64) {
            throw new IllegalArgumentException("código de role inválido");
        }
        Objects.requireNonNull(description, "description");
        if (rank < 0 || rank > 100) {
            throw new IllegalArgumentException("rank fora do intervalo 0..100");
        }
        Objects.requireNonNull(permissions, "permissions");
        PermissionCatalog.requireKnownAll(permissions);
    }

    public boolean grants(String action) {
        return permissions.contains(action);
    }
}

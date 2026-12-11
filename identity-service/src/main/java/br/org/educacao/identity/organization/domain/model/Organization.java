package br.org.educacao.identity.organization.domain.model;

import java.util.Objects;
import java.util.UUID;

public record Organization(UUID id, String name, String slug, OrganizationStatus status) {

    public Organization {
        Objects.requireNonNull(id, "id");
        if (name == null || name.isBlank() || name.length() > 200) {
            throw new IllegalArgumentException("name obrigatório (máx. 200 caracteres)");
        }
        if (slug == null || !slug.matches("[a-z0-9][a-z0-9-]{1,198}")) {
            throw new IllegalArgumentException("slug inválido: minúsculas, dígitos e hífen");
        }
        Objects.requireNonNull(status, "status");
    }
}

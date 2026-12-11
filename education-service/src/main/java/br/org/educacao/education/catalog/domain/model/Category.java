package br.org.educacao.education.catalog.domain.model;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public record Category(UUID id, String slug, String name) {

    private static final Pattern SLUG = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");

    public Category {
        Objects.requireNonNull(id, "id");
        if (slug == null || !SLUG.matcher(slug).matches()) {
            throw new IllegalArgumentException("slug inválido");
        }
        if (name == null || name.isBlank() || name.length() > 100) {
            throw new IllegalArgumentException("name obrigatório com no máximo 100 caracteres");
        }
    }
}

package br.org.educacao.education.catalog.domain.model;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public record Course(UUID id, String slug, String title, CourseStatus status) {

    private static final Pattern SLUG = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");

    public Course {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(status, "status");
        if (slug == null || !SLUG.matcher(slug).matches()) {
            throw new IllegalArgumentException("slug inválido");
        }
        if (title == null || title.isBlank() || title.length() > 200) {
            throw new IllegalArgumentException("title obrigatório com no máximo 200 caracteres");
        }
    }
}

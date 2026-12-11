package br.org.educacao.education.catalog.domain.model;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public record Course(UUID id, String slug, String title, String description, CourseLevel level,
                     Integer workloadHours, String coverUrl, UUID ownerId, CourseStatus status,
                     int version) {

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
        if (description != null && description.length() > 2000) {
            throw new IllegalArgumentException("description com no máximo 2000 caracteres");
        }
        if (level == null) {
            throw new IllegalArgumentException("level obrigatório");
        }
        if (workloadHours != null && (workloadHours < 1 || workloadHours > 10000)) {
            throw new IllegalArgumentException("workloadHours entre 1 e 10000");
        }
        if (coverUrl != null && (coverUrl.length() > 500 || !coverUrl.startsWith("https://"))) {
            throw new IllegalArgumentException("coverUrl deve ser URL https com no máximo 500 caracteres");
        }
        if (version < 0) {
            throw new IllegalArgumentException("version não pode ser negativa");
        }
    }

    public Course(UUID id, String slug, String title, CourseStatus status) {
        this(id, slug, title, null, CourseLevel.ALL, null, null, null, status, 0);
    }

    public Course withStatus(CourseStatus newStatus, int newVersion) {
        return new Course(id, slug, title, description, level, workloadHours, coverUrl, ownerId,
                newStatus, newVersion);
    }
}

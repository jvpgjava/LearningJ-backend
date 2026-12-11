package br.org.educacao.education.catalog.domain.model;

import java.util.Objects;
import java.util.UUID;

public record Lesson(UUID id, UUID moduleId, String title, int position, LessonKind kind, int version) {

    public Lesson {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(moduleId, "moduleId");
        Objects.requireNonNull(kind, "kind");
        if (title == null || title.isBlank() || title.length() > 200) {
            throw new IllegalArgumentException("title obrigatório com no máximo 200 caracteres");
        }
        if (position < 0) {
            throw new IllegalArgumentException("position não pode ser negativa");
        }
        if (version < 0) {
            throw new IllegalArgumentException("version não pode ser negativa");
        }
    }
}

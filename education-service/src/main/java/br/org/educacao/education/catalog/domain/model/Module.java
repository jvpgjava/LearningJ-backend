package br.org.educacao.education.catalog.domain.model;

import java.util.Objects;
import java.util.UUID;

public record Module(UUID id, UUID courseId, String title, int position, int version) {

    public Module {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(courseId, "courseId");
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

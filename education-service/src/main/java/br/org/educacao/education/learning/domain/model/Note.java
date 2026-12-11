package br.org.educacao.education.learning.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Note(UUID id, UUID userId, UUID lessonId, String content,
                   Instant createdAt, Instant updatedAt) {

    public Note {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(lessonId, "lessonId");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (content == null || content.isBlank() || content.length() > 5000) {
            throw new IllegalArgumentException("content obrigatório com no máximo 5000 caracteres");
        }
    }
}

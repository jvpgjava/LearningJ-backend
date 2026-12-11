package br.org.educacao.education.path.domain.model;

import java.time.Instant;
import java.util.UUID;

public record LearningPath(UUID id, String title, String description, UUID ownerId,
                           PathStatus status, Instant createdAt) {

    public LearningPath {
        if (title == null || title.isBlank() || title.length() > 200) {
            throw new IllegalArgumentException("título inválido");
        }
        if (description != null && description.length() > 2000) {
            throw new IllegalArgumentException("descrição longa demais");
        }
    }
}

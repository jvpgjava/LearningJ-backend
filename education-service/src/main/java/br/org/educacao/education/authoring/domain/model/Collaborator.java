package br.org.educacao.education.authoring.domain.model;

import java.util.Objects;
import java.util.UUID;

public record Collaborator(UUID courseId, UUID userId, boolean canEdit, boolean canPublish) {

    public Collaborator {
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(userId, "userId");
    }
}

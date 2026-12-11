package br.org.educacao.education.authoring.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Review(UUID id, UUID courseId, UUID reviewerId, ReviewDecision decision,
                     String comment, Instant createdAt) {

    public Review {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(reviewerId, "reviewerId");
        Objects.requireNonNull(decision, "decision");
        Objects.requireNonNull(createdAt, "createdAt");
        if (comment != null && comment.length() > 2000) {
            throw new IllegalArgumentException("comment com no máximo 2000 caracteres");
        }
        if (decision == ReviewDecision.REJECT && (comment == null || comment.isBlank())) {
            throw new IllegalArgumentException("rejeição exige parecer (comment)");
        }
    }
}

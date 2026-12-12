package br.org.educacao.knowledge.ingestion.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record IngestionJob(UUID id, UUID materialId, int revision, UUID courseId,
                           DocumentState status, int attempt, String failureCode,
                           Instant createdAt, Instant updatedAt) {

    public static final int MAX_ATTEMPTS = 3;

    public IngestionJob {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(materialId, "materialId");
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (revision < 1 || attempt < 0) {
            throw new IllegalArgumentException("revision/attempt inválidos");
        }
    }

    public boolean isActive() {
        return status == DocumentState.RECEIVED || status == DocumentState.EXTRACTING
                || status == DocumentState.EMBEDDING;
    }

    public IngestionJob withStatus(DocumentState newStatus, int newAttempt,
                                   String newFailureCode) {
        return new IngestionJob(id, materialId, revision, courseId, newStatus, newAttempt,
                newFailureCode, createdAt, Instant.now());
    }
}

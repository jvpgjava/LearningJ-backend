package br.org.educacao.ai.generation.domain.model;

import java.time.Instant;
import java.util.UUID;

public record GenerationJob(UUID id, UUID ownerId, GenerationKind kind, JobStatus status,
                            String topic, String difficulty, String language,
                            String promptVersion, String provider, String model,
                            boolean fallback, String outputJson, String answerKeyJson,
                            String errorCode, String idempotencyKey, String requestHash,
                            UUID importedId, UUID reviewedBy, Instant reviewedAt,
                            Instant createdAt, Instant updatedAt) {

    public GenerationJob withStatus(JobStatus newStatus, Instant now) {
        return new GenerationJob(id, ownerId, kind, newStatus, topic, difficulty, language,
                promptVersion, provider, model, fallback, outputJson, answerKeyJson, errorCode,
                idempotencyKey, requestHash, importedId, reviewedBy, reviewedAt, createdAt, now);
    }

    public GenerationJob completed(String providerName, String modelName, boolean isFallback,
                                   String output, String answerKey, Instant now) {
        return new GenerationJob(id, ownerId, kind, JobStatus.PENDING_REVIEW, topic, difficulty,
                language, promptVersion, providerName, modelName, isFallback, output, answerKey,
                null, idempotencyKey, requestHash, importedId, reviewedBy, reviewedAt, createdAt,
                now);
    }

    public GenerationJob failed(String code, Instant now) {
        return new GenerationJob(id, ownerId, kind, JobStatus.FAILED, topic, difficulty, language,
                promptVersion, provider, model, fallback, null, null, code, idempotencyKey,
                requestHash, importedId, reviewedBy, reviewedAt, createdAt, now);
    }

    public GenerationJob reviewed(JobStatus decision, UUID reviewer, Instant now) {
        return new GenerationJob(id, ownerId, kind, decision, topic, difficulty, language,
                promptVersion, provider, model, fallback, outputJson, answerKeyJson, errorCode,
                idempotencyKey, requestHash, importedId, reviewer, now, createdAt, now);
    }

    public GenerationJob imported(UUID educationId, Instant now) {
        return new GenerationJob(id, ownerId, kind, JobStatus.IMPORTED, topic, difficulty,
                language, promptVersion, provider, model, fallback, outputJson, answerKeyJson,
                errorCode, idempotencyKey, requestHash, educationId, reviewedBy, reviewedAt,
                createdAt, now);
    }
}

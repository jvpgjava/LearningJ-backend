package br.org.educacao.knowledge.ingestion.application.port.in;

import br.org.educacao.knowledge.ingestion.domain.model.IngestionJob;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface IngestionUseCase {

    record IndexStatus(UUID materialId, UUID courseId, Integer revision, String state,
                       String jobStatus, Integer attempt, String failureCode, int chunkCount,
                       String modelVersion, Instant updatedAt) {
    }

    record IngestionMetrics(Map<String, Long> jobsByStatus, long indexedDocuments,
                            long revokedDocuments, Long oldestActiveJobAgeSeconds) {
    }

    /** Consome education.material.validated.v1 (idempotente por eventId). */
    Optional<IngestionJob> receiveValidated(UUID eventId, UUID materialId,
                                            UUID organizationId);

    /** Consome education.material.revoked.v1 (idempotente). */
    void receiveRevoked(UUID eventId, UUID materialId);

    IngestionJob processJob(UUID jobId);

    IndexStatus indexStatus(UUID actorId, UUID materialId);

    IngestionJob reindex(UUID actorId, UUID materialId);

    IngestionMetrics metrics();

    int retryFailedJobs();

    int cleanupRevoked();
}

package br.org.educacao.knowledge.adapters.in.web.v1.dto.response;

import br.org.educacao.knowledge.ingestion.application.port.in.IngestionUseCase;
import java.time.Instant;
import java.util.UUID;

public record IndexStatusResponse(UUID materialId, UUID courseId, Integer revision,
                                  String state, String jobStatus, Integer attempt,
                                  String failureCode, int chunkCount, String modelVersion,
                                  Instant updatedAt) {

    public static IndexStatusResponse from(IngestionUseCase.IndexStatus status) {
        return new IndexStatusResponse(status.materialId(), status.courseId(),
                status.revision(), status.state(), status.jobStatus(), status.attempt(),
                status.failureCode(), status.chunkCount(), status.modelVersion(),
                status.updatedAt());
    }
}

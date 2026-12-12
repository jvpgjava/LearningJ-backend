package br.org.educacao.knowledge.adapters.in.web.v1.dto.response;

import br.org.educacao.knowledge.ingestion.domain.model.IngestionJob;
import java.util.UUID;

public record ReindexResponse(UUID jobId, UUID materialId, int revision, String status,
                              String statusUrl) {

    public static ReindexResponse from(IngestionJob job) {
        return new ReindexResponse(job.id(), job.materialId(), job.revision(),
                job.status().name(), "/api/v1/materials/" + job.materialId() + "/index-status");
    }
}

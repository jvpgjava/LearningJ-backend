package br.org.educacao.education.adapters.in.web.v1.dto.response;

import br.org.educacao.education.material.domain.model.Material;
import java.time.Instant;
import java.util.UUID;

public record MaterialResponse(UUID id, UUID courseId, String fileName, long sizeBytes,
                               String mimeType, String license, boolean indexEligible,
                               String status, Instant createdAt) {

    public static MaterialResponse from(Material material) {
        return new MaterialResponse(material.id(), material.courseId(), material.fileName(),
                material.sizeBytes(), material.mimeType(), material.license(),
                material.indexEligible(), material.status().name(), material.createdAt());
    }
}

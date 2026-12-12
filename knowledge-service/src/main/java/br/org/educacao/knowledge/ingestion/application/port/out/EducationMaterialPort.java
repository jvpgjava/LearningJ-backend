package br.org.educacao.knowledge.ingestion.application.port.out;

import java.util.UUID;

/**
 * Material autoritativo no education-service
 * (GET /internal/v1/materials/{id}/access). Falha lança
 * UnavailableException; material inexistente lança NotFoundException.
 */
public interface EducationMaterialPort {

    record MaterialAccess(UUID materialId, UUID courseId, UUID ownerId, String status,
                          boolean indexEligible, String storageKey, String checksumSha256,
                          String fileName, String mimeType, long sizeBytes, String license) {

        public boolean isValidatedAndEligible() {
            return "VALIDATED".equals(status) && indexEligible
                    && storageKey != null && checksumSha256 != null;
        }
    }

    MaterialAccess access(UUID materialId);
}

package br.org.educacao.education.adapters.in.web.v1.dto.response;

import java.util.UUID;

/**
 * Contrato interno consumido por Knowledge/AI. storageKey e checksum só
 * são expostos quando o material está VALIDATED; nunca via gateway.
 */
public record MaterialAccessResponse(UUID materialId, UUID courseId, UUID ownerId, String status,
                                     boolean indexEligible, String storageKey,
                                     String checksumSha256, String fileName, String mimeType,
                                     long sizeBytes, String license) {
}

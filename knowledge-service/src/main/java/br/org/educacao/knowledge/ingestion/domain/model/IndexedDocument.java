package br.org.educacao.knowledge.ingestion.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Revisão indexável de um material. A revisão é do índice: mesmo checksum
 * mantém a revisão; checksum novo gera revisão seguinte. organizationId é
 * escopo projetado opcional (education ainda não modela organização no
 * curso); quando presente, retrieval exige correspondência exata.
 */
public record IndexedDocument(UUID materialId, int revision, UUID courseId,
                              UUID organizationId, UUID ownerId, String checksum,
                              String storageKey, String mimeType, String license,
                              DocumentState state, String failureCode, int chunkCount,
                              String modelVersion, Instant createdAt, Instant updatedAt) {

    public IndexedDocument {
        Objects.requireNonNull(materialId, "materialId");
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (revision < 1) {
            throw new IllegalArgumentException("revision deve ser maior que zero");
        }
        if (checksum == null || checksum.isBlank()) {
            throw new IllegalArgumentException("checksum obrigatório");
        }
    }

    public IndexedDocument withState(DocumentState newState, String newFailureCode,
                                     int newChunkCount, String newModelVersion) {
        return new IndexedDocument(materialId, revision, courseId, organizationId, ownerId,
                checksum, storageKey, mimeType, license, newState, newFailureCode,
                newChunkCount, newModelVersion, createdAt, Instant.now());
    }
}

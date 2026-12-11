package br.org.educacao.knowledge.ingestion.domain.model;

import java.util.Objects;
import java.util.UUID;

public record Document(UUID materialId, int revision, String checksum, DocumentState state) {

    public Document {
        Objects.requireNonNull(materialId, "materialId");
        Objects.requireNonNull(state, "state");
        if (revision < 1) {
            throw new IllegalArgumentException("revision deve ser maior que zero");
        }
        if (checksum == null || checksum.isBlank()) {
            throw new IllegalArgumentException("checksum obrigatório");
        }
    }
}

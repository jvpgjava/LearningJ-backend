package br.org.educacao.knowledge.ingestion.domain.model;

import java.util.Objects;
import java.util.UUID;

public record Chunk(UUID id, UUID materialId, int revision, int ordinal, String locator,
                    String text) {

    public Chunk {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(materialId, "materialId");
        if (revision < 1 || ordinal < 0) {
            throw new IllegalArgumentException("revision/ordinal inválidos");
        }
        if (locator == null || locator.isBlank() || locator.length() > 512) {
            throw new IllegalArgumentException("locator obrigatório com até 512 caracteres");
        }
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("text obrigatório");
        }
    }
}

package br.org.educacao.ai.conversation.domain.model;

import java.util.Objects;
import java.util.UUID;

public record Citation(UUID messageId, UUID citationId, UUID materialId, int revision,
                       String locator, boolean revoked) {

    public Citation {
        Objects.requireNonNull(messageId, "messageId");
        Objects.requireNonNull(citationId, "citationId");
        Objects.requireNonNull(materialId, "materialId");
        if (revision < 1 || locator == null || locator.isBlank()) {
            throw new IllegalArgumentException("revision/locator inválidos");
        }
    }
}

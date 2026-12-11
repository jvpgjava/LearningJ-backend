package br.org.educacao.ai.conversation.domain.model;

import java.util.Objects;
import java.util.UUID;

public record Conversation(UUID id, UUID ownerId, String scope, ConversationStatus status) {

    public Conversation {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(status, "status");
        if (scope == null || scope.isBlank() || scope.length() > 128) {
            throw new IllegalArgumentException("scope obrigatório com no máximo 128 caracteres");
        }
    }
}

package br.org.educacao.ai.conversation.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Message(UUID id, UUID conversationId, String role, String content, String status,
                      String provider, String model, int promptTokens, int completionTokens,
                      String idempotencyKey, UUID replyToId, Instant createdAt) {

    public Message {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(conversationId, "conversationId");
        Objects.requireNonNull(createdAt, "createdAt");
        if (!"USER".equals(role) && !"ASSISTANT".equals(role)) {
            throw new IllegalArgumentException("role deve ser USER ou ASSISTANT");
        }
        if (content == null || content.isBlank() || content.length() > 20000) {
            throw new IllegalArgumentException("content obrigatório com até 20000 caracteres");
        }
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("status obrigatório");
        }
    }
}

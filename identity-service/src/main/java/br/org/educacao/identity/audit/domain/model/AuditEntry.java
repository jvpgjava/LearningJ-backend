package br.org.educacao.identity.audit.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Entrada de auditoria append-only: sem atualização nem exclusão.
 * O campo detail nunca contém token, senha ou conteúdo sensível.
 */
public record AuditEntry(UUID id, UUID actorId, String action, String targetType,
                         UUID targetId, String detail, Instant occurredAt) {

    public AuditEntry {
        Objects.requireNonNull(id, "id");
        if (action == null || action.isBlank() || action.length() > 128) {
            throw new IllegalArgumentException("action obrigatória");
        }
        if (targetType == null || targetType.isBlank() || targetType.length() > 128) {
            throw new IllegalArgumentException("targetType obrigatório");
        }
        Objects.requireNonNull(detail, "detail");
        if (detail.length() > 1024) {
            throw new IllegalArgumentException("detail com no máximo 1024 caracteres");
        }
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}

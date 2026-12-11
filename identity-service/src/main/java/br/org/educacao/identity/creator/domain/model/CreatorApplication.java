package br.org.educacao.identity.creator.domain.model;

import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.shared.domain.exception.ConflictException;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record CreatorApplication(UUID id, UUID userId, String requestedRole, String justification,
                                 ScopeType scopeType, UUID scopeId, ApplicationStatus status,
                                 UUID decidedBy, Instant decidedAt, Instant createdAt) {

    public static final Set<String> CREATOR_ROLES = Set.of("TEACHER", "RESEARCHER", "AUTHOR");

    public CreatorApplication {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(userId, "userId");
        if (!CREATOR_ROLES.contains(requestedRole)) {
            throw new IllegalArgumentException("requestedRole deve ser TEACHER, RESEARCHER ou AUTHOR");
        }
        if (justification == null || justification.isBlank() || justification.length() > 2000) {
            throw new IllegalArgumentException("justification obrigatória (máx. 2000 caracteres)");
        }
        Objects.requireNonNull(scopeType, "scopeType");
        if (scopeType != ScopeType.GLOBAL && scopeId == null) {
            throw new IllegalArgumentException("scopeId obrigatório para escopo não global");
        }
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
    }

    public CreatorApplication decide(ApplicationStatus newStatus, UUID reviewerId, Instant now) {
        if (status != ApplicationStatus.PENDING) {
            throw new ConflictException("pedido já decidido");
        }
        if (newStatus == ApplicationStatus.PENDING) {
            throw new IllegalArgumentException("decisão deve ser APPROVED ou REJECTED");
        }
        if (reviewerId.equals(userId)) {
            throw new IllegalArgumentException("autoaprovação proibida");
        }
        return new CreatorApplication(id, userId, requestedRole, justification, scopeType,
                scopeId, newStatus, reviewerId, now, createdAt);
    }

    public CreatorApplication revoke(UUID reviewerId, Instant now) {
        if (status != ApplicationStatus.APPROVED) {
            throw new ConflictException("somente pedido aprovado pode ser revogado");
        }
        return new CreatorApplication(id, userId, requestedRole, justification, scopeType,
                scopeId, ApplicationStatus.REVOKED, reviewerId, now, createdAt);
    }
}

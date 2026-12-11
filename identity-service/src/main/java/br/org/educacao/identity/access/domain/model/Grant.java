package br.org.educacao.identity.access.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Grant(UUID id, UUID userId, String roleCode, ScopeType scopeType, UUID scopeId,
                    Instant startsAt, Instant expiresAt, Instant revokedAt, UUID grantedBy) {

    public Grant {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(userId, "userId");
        if (roleCode == null || roleCode.isBlank()) {
            throw new IllegalArgumentException("roleCode obrigatório");
        }
        Objects.requireNonNull(scopeType, "scopeType");
        if (scopeType != ScopeType.GLOBAL && scopeId == null) {
            throw new IllegalArgumentException("scopeId obrigatório para escopo não global");
        }
        Objects.requireNonNull(startsAt, "startsAt");
        if (expiresAt != null && !expiresAt.isAfter(startsAt)) {
            throw new IllegalArgumentException("expiresAt deve ser posterior a startsAt");
        }
    }

    public boolean isActiveAt(Instant now) {
        if (revokedAt != null) {
            return false;
        }
        if (now.isBefore(startsAt)) {
            return false;
        }
        return expiresAt == null || now.isBefore(expiresAt);
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public Grant revoke(Instant now) {
        if (revokedAt != null) {
            return this;
        }
        return new Grant(id, userId, roleCode, scopeType, scopeId, startsAt, expiresAt, now, grantedBy);
    }

    public boolean covers(ScopeType wantedType, UUID wantedId) {
        if (scopeType == ScopeType.GLOBAL) {
            return true;
        }
        return scopeType == wantedType && Objects.equals(scopeId, wantedId);
    }
}

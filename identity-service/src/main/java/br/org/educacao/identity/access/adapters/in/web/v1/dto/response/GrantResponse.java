package br.org.educacao.identity.access.adapters.in.web.v1.dto.response;

import br.org.educacao.identity.access.domain.model.Grant;
import java.time.Instant;
import java.util.UUID;

public record GrantResponse(UUID id, UUID userId, String roleCode, String scopeType, UUID scopeId,
                            Instant startsAt, Instant expiresAt, Instant revokedAt) {

    public static GrantResponse from(Grant grant) {
        return new GrantResponse(grant.id(), grant.userId(), grant.roleCode(),
                grant.scopeType().name(), grant.scopeId(), grant.startsAt(), grant.expiresAt(),
                grant.revokedAt());
    }
}

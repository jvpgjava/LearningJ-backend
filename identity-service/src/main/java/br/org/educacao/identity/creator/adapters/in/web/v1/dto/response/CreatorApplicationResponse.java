package br.org.educacao.identity.creator.adapters.in.web.v1.dto.response;

import br.org.educacao.identity.creator.domain.model.CreatorApplication;
import java.time.Instant;
import java.util.UUID;

public record CreatorApplicationResponse(UUID id, UUID userId, String requestedRole,
                                         String justification, String scopeType, UUID scopeId,
                                         String status, UUID decidedBy, Instant decidedAt,
                                         Instant createdAt) {

    public static CreatorApplicationResponse from(CreatorApplication application) {
        return new CreatorApplicationResponse(application.id(), application.userId(),
                application.requestedRole(), application.justification(),
                application.scopeType().name(), application.scopeId(),
                application.status().name(), application.decidedBy(), application.decidedAt(),
                application.createdAt());
    }
}

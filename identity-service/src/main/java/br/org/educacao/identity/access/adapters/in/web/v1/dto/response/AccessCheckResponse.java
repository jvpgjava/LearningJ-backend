package br.org.educacao.identity.access.adapters.in.web.v1.dto.response;

import br.org.educacao.identity.access.domain.model.AccessDecision;
import java.time.Instant;

public record AccessCheckResponse(boolean allowed, String reason, long revision, Instant expiresAt) {

    public static AccessCheckResponse from(AccessDecision decision) {
        return new AccessCheckResponse(decision.allowed(), decision.reason(),
                decision.revision(), decision.expiresAt());
    }
}

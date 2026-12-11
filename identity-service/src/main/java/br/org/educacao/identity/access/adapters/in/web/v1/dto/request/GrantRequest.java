package br.org.educacao.identity.access.adapters.in.web.v1.dto.request;

import br.org.educacao.identity.access.domain.model.ScopeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public record GrantRequest(
        @NotNull UUID userId,
        @NotBlank String roleCode,
        @NotNull ScopeType scopeType,
        UUID scopeId,
        Instant startsAt,
        Instant expiresAt) {
}

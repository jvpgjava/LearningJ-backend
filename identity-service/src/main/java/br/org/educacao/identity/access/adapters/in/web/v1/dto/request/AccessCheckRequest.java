package br.org.educacao.identity.access.adapters.in.web.v1.dto.request;

import br.org.educacao.identity.access.domain.model.ScopeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AccessCheckRequest(
        @NotNull UUID userId,
        @NotBlank String action,
        @NotNull ScopeType scopeType,
        UUID scopeId) {
}

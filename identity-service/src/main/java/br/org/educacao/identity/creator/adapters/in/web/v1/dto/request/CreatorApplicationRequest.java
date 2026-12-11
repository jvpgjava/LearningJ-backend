package br.org.educacao.identity.creator.adapters.in.web.v1.dto.request;

import br.org.educacao.identity.access.domain.model.ScopeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreatorApplicationRequest(
        @NotBlank String requestedRole,
        @NotBlank @Size(max = 2000) String justification,
        @NotNull ScopeType scopeType,
        UUID scopeId) {
}

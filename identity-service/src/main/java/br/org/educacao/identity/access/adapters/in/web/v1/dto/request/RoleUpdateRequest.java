package br.org.educacao.identity.access.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record RoleUpdateRequest(
        @NotBlank @Size(max = 256) String description,
        @Min(0) @Max(100) int rank,
        @NotEmpty Set<String> permissions) {
}

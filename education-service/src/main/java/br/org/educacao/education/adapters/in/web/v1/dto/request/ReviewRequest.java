package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewRequest(
        @NotNull String decision,
        @Size(max = 2000) String comment) {
}

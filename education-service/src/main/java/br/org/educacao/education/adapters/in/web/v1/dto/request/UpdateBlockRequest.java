package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateBlockRequest(
        @NotNull String kind,
        @NotBlank @Size(max = 20000) String content,
        @Min(0) int position) {
}

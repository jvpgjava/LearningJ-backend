package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreatePathRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 2000) String description) {
}

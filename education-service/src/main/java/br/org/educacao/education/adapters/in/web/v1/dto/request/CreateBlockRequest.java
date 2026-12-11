package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateBlockRequest(
        String kind,
        @NotBlank @Size(max = 20000) String content,
        Integer position) {
}

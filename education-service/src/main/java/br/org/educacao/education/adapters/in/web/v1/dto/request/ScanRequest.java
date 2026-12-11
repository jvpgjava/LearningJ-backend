package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ScanRequest(
        @NotBlank String verdict,
        @Size(max = 200) String scanner) {
}

package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Size;

public record RevokeCertificateRequest(
        @Size(max = 1000) String reason) {
}

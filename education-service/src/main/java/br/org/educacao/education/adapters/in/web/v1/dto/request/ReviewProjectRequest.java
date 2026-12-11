package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Size;

public record ReviewProjectRequest(
        @Size(max = 2000) String feedback) {
}

package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Min;

public record UpdateProgressRequest(
        @Min(0) int positionSeconds,
        Boolean completed) {
}

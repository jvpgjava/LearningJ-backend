package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Size;

public record UpdateMaterialRequest(
        @Size(max = 200) String license,
        Boolean indexEligible) {
}

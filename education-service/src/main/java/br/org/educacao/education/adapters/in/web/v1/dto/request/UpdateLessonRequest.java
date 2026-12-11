package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateLessonRequest(
        @NotBlank @Size(max = 200) String title,
        @Min(0) int position,
        @NotNull String kind,
        @NotNull @Min(1) Integer expectedVersion) {
}

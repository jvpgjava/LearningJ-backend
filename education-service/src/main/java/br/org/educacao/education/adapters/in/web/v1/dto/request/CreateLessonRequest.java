package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateLessonRequest(
        @NotBlank @Size(max = 200) String title,
        Integer position,
        String kind) {
}

package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AddQuizQuestionRequest(
        @NotNull UUID questionId,
        @Min(1) double points) {
}

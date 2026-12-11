package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateQuizRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 2000) String description,
        @Min(0) @Max(100) double passingScore,
        @Min(1) Integer durationMinutes,
        @Min(1) Integer maxAttempts,
        String feedbackPolicy) {
}

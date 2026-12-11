package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateRubricRequest(
        @NotBlank @Size(max = 200) String title,
        List<CriterionRequest> criteria) {

    public record CriterionRequest(
            @NotBlank @Size(max = 200) String title,
            @Min(1) double maxScore,
            @Size(max = 1000) String description) {
    }
}

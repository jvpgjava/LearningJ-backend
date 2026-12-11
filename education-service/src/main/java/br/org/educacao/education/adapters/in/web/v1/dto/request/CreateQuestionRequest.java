package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record CreateQuestionRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 10000) String statement,
        @NotNull String type,
        List<OptionRequest> options) {

    public record OptionRequest(
            @NotBlank @Size(max = 2000) String text,
            boolean correct,
            @Min(0) int position) {
    }
}

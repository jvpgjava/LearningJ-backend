package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record GradeAttemptRequest(
        List<ManualScoreRequest> scores,
        Map<UUID, Double> rubricScores,
        @Size(max = 2000) String feedback) {

    public record ManualScoreRequest(
            UUID questionId,
            @Min(0) @Max(1) double score,
            @Size(max = 2000) String feedback) {
    }
}

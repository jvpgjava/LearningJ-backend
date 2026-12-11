package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record SubmitAttemptRequest(
        List<AnswerRequest> answers) {

    public record AnswerRequest(
            UUID questionId,
            List<UUID> selectedOptionIds,
            @Size(max = 10000) String answerText) {
    }
}

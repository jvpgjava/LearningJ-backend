package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdateQuestionRequest(
        @Size(max = 200) String title,
        @Size(max = 10000) String statement,
        List<CreateQuestionRequest.OptionRequest> options) {
}

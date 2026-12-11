package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateNoteRequest(
        @NotNull UUID lessonId,
        @NotBlank @Size(max = 5000) String content) {
}

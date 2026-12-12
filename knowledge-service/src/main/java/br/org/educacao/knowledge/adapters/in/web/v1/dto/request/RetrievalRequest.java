package br.org.educacao.knowledge.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record RetrievalRequest(@NotNull UUID actorId, @NotNull UUID courseId, UUID lessonId,
                               UUID organizationId,
                               @NotBlank @Size(max = 2000) String query, Integer topK) {

    public int topKOrDefault() {
        return topK == null ? 5 : topK;
    }
}

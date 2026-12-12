package br.org.educacao.knowledge.adapters.in.web.v1.dto.response;

import br.org.educacao.knowledge.retrieval.application.port.in.RetrievalUseCase;
import java.util.List;
import java.util.UUID;

public record RetrievalResponse(UUID courseId, List<ChunkResponse> chunks) {

    public record ChunkResponse(UUID citationId, UUID materialId, int revision, UUID courseId,
                                String locator, String text, double score) {
    }

    public static RetrievalResponse from(RetrievalUseCase.RetrievalResult result) {
        return new RetrievalResponse(result.courseId(), result.chunks().stream()
                .map(c -> new ChunkResponse(c.citationId(), c.materialId(), c.revision(),
                        c.courseId(), c.locator(), c.text(), c.score()))
                .toList());
    }
}

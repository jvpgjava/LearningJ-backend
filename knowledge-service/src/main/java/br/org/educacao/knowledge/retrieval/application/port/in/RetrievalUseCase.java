package br.org.educacao.knowledge.retrieval.application.port.in;

import java.util.List;
import java.util.UUID;

public interface RetrievalUseCase {

    record RetrievedChunk(UUID citationId, UUID materialId, int revision, UUID courseId,
                          String locator, String text, double score) {
    }

    record RetrievalResult(UUID courseId, List<RetrievedChunk> chunks) {
    }

    RetrievalResult retrieve(UUID actorId, UUID courseId, UUID lessonId,
                             UUID organizationId, String query, int topK);
}

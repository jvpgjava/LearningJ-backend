package br.org.educacao.ai.tutor.application.port.out;

import java.util.List;
import java.util.UUID;

/**
 * Recuperação de fontes autorizadas no knowledge-service
 * (POST /internal/v1/retrieval). Falha lança UnavailableException e
 * nenhuma resposta fundamentada é produzida sem contexto autorizado.
 */
public interface KnowledgeRetrievalPort {

    record Source(UUID citationId, UUID materialId, int revision, UUID courseId,
                  String locator, String text, double score) {
    }

    List<Source> retrieve(UUID actorId, UUID courseId, UUID lessonId, String query, int topK);
}

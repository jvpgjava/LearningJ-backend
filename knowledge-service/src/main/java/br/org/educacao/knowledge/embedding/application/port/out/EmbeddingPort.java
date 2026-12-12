package br.org.educacao.knowledge.embedding.application.port.out;

import java.util.List;

/**
 * Porta de embeddings. Implementações: ONNX local (produção, via Spring AI
 * transformers) e determinística offline (dev/testes, rotulada). Vetores
 * devem ser finitos, de dimensão consistente e normalizados.
 */
public interface EmbeddingPort {

    String modelVersion();

    int dimension();

    String modelChecksum();

    List<float[]> embed(List<String> texts);
}

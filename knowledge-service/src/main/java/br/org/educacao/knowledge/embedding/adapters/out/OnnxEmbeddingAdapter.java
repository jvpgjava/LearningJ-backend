package br.org.educacao.knowledge.embedding.adapters.out;

import br.org.educacao.knowledge.embedding.application.port.out.EmbeddingPort;
import java.util.List;
import java.util.Objects;
import org.springframework.ai.embedding.EmbeddingModel;

/**
 * Fronteira ONNX: delega ao EmbeddingModel local do Spring AI
 * (transformers/ONNX Runtime) configurado pelo operador com modelo e
 * tokenizer locais versionados. Sem modelo configurado, a aplicação não
 * sobe neste provider (fail-closed, sem fallback silencioso).
 * Benchmark/recall e round-trip pgvector ainda não executados nesta VM.
 */
public class OnnxEmbeddingAdapter implements EmbeddingPort {

    private final EmbeddingModel model;
    private final String modelVersion;
    private final String modelChecksum;
    private final int dimension;

    public OnnxEmbeddingAdapter(EmbeddingModel model, String modelVersion,
                                String modelChecksum) {
        this.model = Objects.requireNonNull(model, "model");
        if (modelVersion == null || modelVersion.isBlank()
                || DeterministicHashEmbeddingAdapter.MODEL_VERSION.equals(modelVersion)) {
            throw new IllegalArgumentException(
                    "knowledge.embedding.model-version deve identificar o modelo ONNX");
        }
        if (modelChecksum == null || !modelChecksum.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException(
                    "knowledge.embedding.model-checksum deve ser SHA-256 do artefato");
        }
        this.modelVersion = modelVersion;
        this.modelChecksum = modelChecksum;
        this.dimension = model.dimensions();
        if (dimension <= 0) {
            throw new IllegalStateException("dimensão do modelo ONNX desconhecida");
        }
    }

    @Override
    public String modelVersion() {
        return modelVersion;
    }

    @Override
    public int dimension() {
        return dimension;
    }

    @Override
    public String modelChecksum() {
        return modelChecksum;
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        List<float[]> vectors = model.embed(texts);
        if (vectors == null || vectors.size() != texts.size()) {
            throw new IllegalStateException("modelo ONNX retornou embeddings incompletos");
        }
        return vectors;
    }
}

package br.org.educacao.knowledge.embedding.infrastructure.config;

import br.org.educacao.knowledge.embedding.adapters.out.DeterministicHashEmbeddingAdapter;
import br.org.educacao.knowledge.embedding.adapters.out.OnnxEmbeddingAdapter;
import br.org.educacao.knowledge.embedding.application.port.out.EmbeddingPort;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EmbeddingConfig {

    @Bean
    public EmbeddingPort embeddingPort(
            @Value("${knowledge.embedding.provider:deterministic}") String provider,
            @Value("${knowledge.embedding.model-version:}") String modelVersion,
            @Value("${knowledge.embedding.model-checksum:}") String modelChecksum,
            ObjectProvider<EmbeddingModel> embeddingModel) {
        if ("onnx".equalsIgnoreCase(provider)) {
            EmbeddingModel model = embeddingModel.getIfAvailable();
            if (model == null) {
                throw new IllegalStateException(
                        "provider=onnx sem EmbeddingModel local configurado");
            }
            return new OnnxEmbeddingAdapter(model, modelVersion, modelChecksum);
        }
        if ("deterministic".equalsIgnoreCase(provider)) {
            return new DeterministicHashEmbeddingAdapter();
        }
        throw new IllegalStateException("knowledge.embedding.provider desconhecido: " + provider);
    }
}

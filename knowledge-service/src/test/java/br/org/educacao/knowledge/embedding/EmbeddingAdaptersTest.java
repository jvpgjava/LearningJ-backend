package br.org.educacao.knowledge.embedding;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.knowledge.embedding.adapters.out.DeterministicHashEmbeddingAdapter;
import br.org.educacao.knowledge.embedding.adapters.out.OnnxEmbeddingAdapter;
import br.org.educacao.knowledge.embedding.infrastructure.config.EmbeddingConfig;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;

class EmbeddingAdaptersTest {

    @Test
    void deterministicoEhEstavelFinitoENormalizado() {
        var adapter = new DeterministicHashEmbeddingAdapter();
        List<float[]> vectors = adapter.embed(List.of("fotossíntese nas plantas",
                "fotossíntese nas plantas", ""));
        assertEquals(384, adapter.dimension());
        assertEquals("deterministic-hash-v1", adapter.modelVersion());
        assertEquals(64, adapter.modelChecksum().length());
        double norm = 0;
        for (int i = 0; i < 384; i++) {
            assertEquals(vectors.get(0)[i], vectors.get(1)[i]);
            assertTrue(Float.isFinite(vectors.get(0)[i]));
            norm += (double) vectors.get(0)[i] * vectors.get(0)[i];
        }
        assertEquals(1.0, Math.sqrt(norm), 0.001);
    }

    @Test
    void onnxDelegaAoModeloLocalEValidaRegistro() {
        EmbeddingModel model = Mockito.mock(EmbeddingModel.class);
        Mockito.when(model.dimensions()).thenReturn(4);
        Mockito.when(model.embed(List.of("texto")))
                .thenReturn(List.of(new float[] {1, 0, 0, 0}));
        var adapter = new OnnxEmbeddingAdapter(model, "modelo-onnx-v1", "a".repeat(64));
        assertEquals(4, adapter.dimension());
        assertEquals(1, adapter.embed(List.of("texto")).size());
        assertThrows(IllegalArgumentException.class,
                () -> new OnnxEmbeddingAdapter(model, "deterministic-hash-v1", "a".repeat(64)));
        assertThrows(IllegalArgumentException.class,
                () -> new OnnxEmbeddingAdapter(model, "modelo", "sem-checksum"));
    }

    @Test
    void configOnnxSemModeloFalhaFechado() {
        EmbeddingConfig config = new EmbeddingConfig();
        @SuppressWarnings("unchecked")
        ObjectProvider<EmbeddingModel> empty = Mockito.mock(ObjectProvider.class);
        Mockito.when(empty.getIfAvailable()).thenReturn(null);
        assertThrows(IllegalStateException.class,
                () -> config.embeddingPort("onnx", "m", "a".repeat(64), empty));
        assertEquals("deterministic-hash-v1",
                config.embeddingPort("deterministic", "", "", empty).modelVersion());
        assertThrows(IllegalStateException.class,
                () -> config.embeddingPort("desconhecido", "", "", empty));
    }
}

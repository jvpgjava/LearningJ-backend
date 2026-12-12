package br.org.educacao.knowledge.ingestion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.org.educacao.knowledge.embedding.adapters.out.DeterministicHashEmbeddingAdapter;
import br.org.educacao.knowledge.embedding.application.port.out.EmbeddingPort;
import br.org.educacao.knowledge.ingestion.adapters.out.parser.TextDocumentParser;
import br.org.educacao.knowledge.ingestion.adapters.out.storage.HttpMaterialContentAdapter;
import br.org.educacao.knowledge.ingestion.application.port.out.EducationMaterialPort;
import br.org.educacao.knowledge.ingestion.application.usecase.IngestionService;
import br.org.educacao.knowledge.ingestion.domain.model.Chunk;
import br.org.educacao.knowledge.ingestion.domain.model.DocumentState;
import br.org.educacao.knowledge.ingestion.domain.model.IndexedDocument;
import br.org.educacao.knowledge.ingestion.domain.model.IngestionJob;
import br.org.educacao.knowledge.shared.application.port.out.CourseAccessPort;
import br.org.educacao.knowledge.shared.domain.exception.NotFoundException;
import br.org.educacao.knowledge.shared.domain.exception.UnavailableException;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class IngestionExtraTest {

    private static final UUID COURSE = UUID.randomUUID();
    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID MATERIAL = UUID.randomUUID();

    private IngestionService service(FakeKnowledgeStore store,
                                     EducationMaterialPort.MaterialAccess access,
                                     byte[] content, EmbeddingPort embeddings) {
        return new IngestionService(store, id -> access,
                (key, max) -> content, new TextDocumentParser(), embeddings,
                (u, c, l) -> new CourseAccessPort.CourseAccess(true, true, false,
                        "PUBLISHED", false),
                (a, t, e, p) -> { }, Runnable::run, 1_000_000);
    }

    private EducationMaterialPort.MaterialAccess access(byte[] content, String mime) {
        return new EducationMaterialPort.MaterialAccess(MATERIAL, COURSE, OWNER, "VALIDATED",
                true, "k/a.md", IngestionServiceTest.sha256(content), "a.md", mime,
                content.length, null);
    }

    @Test
    void documentoVazioECorrompidoFalham() {
        FakeKnowledgeStore store = new FakeKnowledgeStore();
        byte[] empty = "   \n  ".getBytes(StandardCharsets.UTF_8);
        var job = service(store, access(empty, "text/plain"), empty,
                new DeterministicHashEmbeddingAdapter())
                .receiveValidated(UUID.randomUUID(), MATERIAL, null).orElseThrow();
        assertEquals("EMPTY_DOCUMENT", job.failureCode());

        FakeKnowledgeStore store2 = new FakeKnowledgeStore();
        byte[] corrupt = {(byte) 0xff, (byte) 0xfe};
        var job2 = service(store2, access(corrupt, "text/plain"), corrupt,
                new DeterministicHashEmbeddingAdapter())
                .receiveValidated(UUID.randomUUID(), MATERIAL, null).orElseThrow();
        assertEquals("CORRUPT_FILE", job2.failureCode());
    }

    @Test
    void falhaDeEmbeddingEhRetryable() {
        FakeKnowledgeStore store = new FakeKnowledgeStore();
        byte[] content = "# Aula\nTexto válido sobre células.".getBytes(StandardCharsets.UTF_8);
        EmbeddingPort broken = new EmbeddingPort() {
            @Override
            public String modelVersion() {
                return "broken-v1";
            }

            @Override
            public int dimension() {
                return 4;
            }

            @Override
            public String modelChecksum() {
                return "a".repeat(64);
            }

            @Override
            public List<float[]> embed(List<String> texts) {
                throw new IllegalStateException("onnx falhou");
            }
        };
        var job = service(store, access(content, "text/markdown"), content, broken)
                .receiveValidated(UUID.randomUUID(), MATERIAL, null).orElseThrow();
        assertEquals("EMBEDDING_FAILED", job.failureCode());
        assertTrue(store.candidates.isEmpty());
    }

    @Test
    void processJobIdempotenteEEstadosFinais() {
        FakeKnowledgeStore store = new FakeKnowledgeStore();
        byte[] content = "# Aula\nTexto válido.".getBytes(StandardCharsets.UTF_8);
        IngestionService service = service(store, access(content, "text/markdown"), content,
                new DeterministicHashEmbeddingAdapter());
        var job = service.receiveValidated(UUID.randomUUID(), MATERIAL, null).orElseThrow();
        assertEquals(DocumentState.INDEXED, service.processJob(job.id()).status());
        assertThrows(NotFoundException.class, () -> service.processJob(UUID.randomUUID()));
        service.receiveRevoked(UUID.randomUUID(), MATERIAL);
        assertEquals(0, service.cleanupRevoked());
        assertTrue(service.metrics().revokedDocuments() >= 1);
    }

    @Test
    void reindexMaterialNaoElegivelEh404() {
        FakeKnowledgeStore store = new FakeKnowledgeStore();
        byte[] content = "texto".getBytes(StandardCharsets.UTF_8);
        var notEligible = new EducationMaterialPort.MaterialAccess(MATERIAL, COURSE, OWNER,
                "VALIDATED", false, "k", IngestionServiceTest.sha256(content), "a.md",
                "text/markdown", 5, null);
        assertThrows(NotFoundException.class,
                () -> service(store, notEligible, content,
                        new DeterministicHashEmbeddingAdapter()).reindex(OWNER, MATERIAL));
    }

    @Test
    void validacaoDeDominio() {
        assertThrows(IllegalArgumentException.class,
                () -> new Chunk(UUID.randomUUID(), MATERIAL, 0, 0, "loc", "texto"));
        assertThrows(IllegalArgumentException.class,
                () -> new Chunk(UUID.randomUUID(), MATERIAL, 1, 0, " ", "texto"));
        assertThrows(IllegalArgumentException.class,
                () -> new Chunk(UUID.randomUUID(), MATERIAL, 1, 0, "loc", " "));
        Instant now = Instant.now();
        assertThrows(IllegalArgumentException.class, () -> new IngestionJob(
                UUID.randomUUID(), MATERIAL, 0, COURSE, DocumentState.RECEIVED, 0, null,
                now, now));
        assertThrows(IllegalArgumentException.class, () -> new IndexedDocument(
                MATERIAL, 1, COURSE, null, OWNER, " ", "k", "text/plain", null,
                DocumentState.RECEIVED, null, 0, null, now, now));
    }

    @Test
    @SuppressWarnings("unchecked")
    void storageFetchSucessoLimiteEErro() throws Exception {
        HttpClient http = mock(HttpClient.class);
        HttpResponse<InputStream> ok = mock(HttpResponse.class);
        when(ok.statusCode()).thenReturn(200);
        when(ok.body()).thenReturn(new ByteArrayInputStream("conteudo".getBytes(
                StandardCharsets.UTF_8)));
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(ok);
        var adapter = new HttpMaterialContentAdapter("https://storage.exemplo/bucket", http);
        assertEquals("conteudo", new String(adapter.fetch("a/b.md", 100),
                StandardCharsets.UTF_8));
        when(ok.body()).thenReturn(new ByteArrayInputStream(new byte[200]));
        assertThrows(IllegalArgumentException.class, () -> adapter.fetch("a/b.md", 100));
        HttpResponse<InputStream> notFound = mock(HttpResponse.class);
        when(notFound.statusCode()).thenReturn(404);
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(notFound);
        assertThrows(UnavailableException.class, () -> adapter.fetch("a/b.md", 100));
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new java.io.IOException("rede"));
        assertThrows(UnavailableException.class, () -> adapter.fetch("a/b.md", 100));
    }
}

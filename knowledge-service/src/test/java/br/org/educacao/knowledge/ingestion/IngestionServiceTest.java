package br.org.educacao.knowledge.ingestion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.knowledge.embedding.adapters.out.DeterministicHashEmbeddingAdapter;
import br.org.educacao.knowledge.ingestion.adapters.out.parser.TextDocumentParser;
import br.org.educacao.knowledge.ingestion.application.port.out.EducationMaterialPort;
import br.org.educacao.knowledge.ingestion.application.usecase.IngestionService;
import br.org.educacao.knowledge.ingestion.domain.model.DocumentState;
import br.org.educacao.knowledge.ingestion.domain.model.IngestionJob;
import br.org.educacao.knowledge.shared.domain.exception.NotFoundException;
import br.org.educacao.knowledge.shared.domain.exception.QuotaExceededException;
import br.org.educacao.knowledge.shared.domain.exception.UnavailableException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class IngestionServiceTest {

    private static final UUID COURSE = UUID.randomUUID();
    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID MATERIAL = UUID.randomUUID();
    private static final String TEXT = "# Fotossíntese\nA fotossíntese converte luz em energia "
            + "química nas plantas. O processo usa clorofila e libera oxigênio.\n"
            + "# Respiração\nA respiração celular consome glicose e produz ATP.";

    private FakeKnowledgeStore store;
    private FakeEducation education;
    private List<String> events;
    private IngestionService service;
    private byte[] content;

    static class FakeEducation implements EducationMaterialPort {
        EducationMaterialPort.MaterialAccess access;
        boolean unavailable;

        @Override
        public MaterialAccess access(UUID materialId) {
            if (unavailable) {
                throw new UnavailableException("education fora");
            }
            return access;
        }
    }

    @BeforeEach
    void setUp() {
        store = new FakeKnowledgeStore();
        education = new FakeEducation();
        events = new ArrayList<>();
        content = TEXT.getBytes(StandardCharsets.UTF_8);
        education.access = access("VALIDATED", true, sha256(content), "text/markdown",
                content.length);
        Executor direct = Runnable::run;
        service = new IngestionService(store, education,
                (storageKey, maxBytes) -> content, new TextDocumentParser(),
                new DeterministicHashEmbeddingAdapter(),
                (userId, courseId, lessonId) -> new br.org.educacao.knowledge.shared
                        .application.port.out.CourseAccessPort.CourseAccess(
                        true, userId.equals(OWNER), false, "PUBLISHED", false),
                (aggregateId, type, eventType, payload) -> events.add(eventType),
                direct, 1_000_000);
    }

    private EducationMaterialPort.MaterialAccess access(String status, boolean eligible,
                                                        String checksum, String mime,
                                                        long size) {
        return new EducationMaterialPort.MaterialAccess(MATERIAL, COURSE, OWNER, status,
                eligible, "courses/x/materials/y/aula.md", checksum, "aula.md", mime, size,
                "CC-BY");
    }

    static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void indexaMaterialValidadoComChunksECitacoes() {
        IngestionJob job = service.receiveValidated(UUID.randomUUID(), MATERIAL, null)
                .orElseThrow();
        assertEquals(DocumentState.INDEXED, job.status());
        assertEquals(1, job.revision());
        assertFalse(store.candidates.isEmpty());
        assertTrue(store.candidates.stream()
                .anyMatch(c -> c.chunk().locator().contains("Fotossíntese")));
        assertEquals(List.of("knowledge.document.indexed.v1"), events);
        var status = service.indexStatus(OWNER, MATERIAL);
        assertEquals("INDEXED", status.state());
        assertEquals("deterministic-hash-v1", status.modelVersion());
        assertTrue(status.chunkCount() > 0);
    }

    @Test
    void eventoDuplicadoEIdempotente() {
        UUID eventId = UUID.randomUUID();
        service.receiveValidated(eventId, MATERIAL, null);
        int jobs = store.jobs.size();
        service.receiveValidated(eventId, MATERIAL, null);
        service.receiveValidated(UUID.randomUUID(), MATERIAL, null);
        assertEquals(jobs, store.jobs.size());
    }

    @Test
    void materialNaoElegivelNaoIndexa() {
        education.access = access("QUARANTINED", false, sha256(content), "text/markdown",
                content.length);
        assertTrue(service.receiveValidated(UUID.randomUUID(), MATERIAL, null).isEmpty());
        education.access = access("VALIDATED", false, sha256(content), "text/markdown",
                content.length);
        assertTrue(service.receiveValidated(UUID.randomUUID(), MATERIAL, null).isEmpty());
        assertTrue(store.candidates.isEmpty());
    }

    @Test
    void checksumDivergenteFalhaSemIndexar() {
        education.access = access("VALIDATED", true, "0".repeat(64), "text/markdown",
                content.length);
        IngestionJob job = service.receiveValidated(UUID.randomUUID(), MATERIAL, null)
                .orElseThrow();
        assertEquals(DocumentState.FAILED, job.status());
        assertEquals("CHECKSUM_MISMATCH", job.failureCode());
        assertTrue(store.candidates.isEmpty());
    }

    @Test
    void formatoNaoSuportadoFalhaHonestamente() {
        byte[] pdf = "%PDF-1.7 conteudo".getBytes(StandardCharsets.UTF_8);
        content = pdf;
        education.access = new EducationMaterialPort.MaterialAccess(MATERIAL, COURSE, OWNER,
                "VALIDATED", true, "courses/x/a.pdf", sha256(pdf), "a.pdf",
                "application/pdf", pdf.length, null);
        IngestionJob job = service.receiveValidated(UUID.randomUUID(), MATERIAL, null)
                .orElseThrow();
        assertEquals("UNSUPPORTED_FORMAT", job.failureCode());
        assertTrue(store.candidates.isEmpty());
    }

    @Test
    void arquivoGiganteFalha() {
        education.access = access("VALIDATED", true, sha256(content), "text/markdown",
                999_999_999L);
        IngestionJob job = service.receiveValidated(UUID.randomUUID(), MATERIAL, null)
                .orElseThrow();
        assertEquals("CONTENT_TOO_LARGE", job.failureCode());
    }

    @Test
    void revogacaoRemoveChunksEImpedeRetorno() {
        service.receiveValidated(UUID.randomUUID(), MATERIAL, null);
        assertFalse(store.candidates.isEmpty());
        UUID eventId = UUID.randomUUID();
        service.receiveRevoked(eventId, MATERIAL);
        service.receiveRevoked(eventId, MATERIAL);
        assertTrue(store.listCandidates(COURSE, null).isEmpty());
        assertEquals("REVOKED", service.indexStatus(OWNER, MATERIAL).state());
    }

    @Test
    void novaRevisaoSubstituiAntiga() {
        service.receiveValidated(UUID.randomUUID(), MATERIAL, null);
        content = "# Novo\nConteúdo atualizado sobre mitose e meiose celular."
                .getBytes(StandardCharsets.UTF_8);
        education.access = access("VALIDATED", true, sha256(content), "text/markdown",
                content.length);
        IngestionJob job = service.receiveValidated(UUID.randomUUID(), MATERIAL, null)
                .orElseThrow();
        assertEquals(2, job.revision());
        assertTrue(store.listCandidates(COURSE, null).stream()
                .allMatch(c -> c.chunk().revision() == 2));
    }

    @Test
    void reindexExigeDonoOuColaboradorEQuota() {
        service.receiveValidated(UUID.randomUUID(), MATERIAL, null);
        assertThrows(NotFoundException.class,
                () -> service.indexStatus(UUID.randomUUID(), MATERIAL));
        assertThrows(NotFoundException.class,
                () -> service.reindex(UUID.randomUUID(), MATERIAL));
        IngestionJob job = service.reindex(OWNER, MATERIAL);
        assertEquals(DocumentState.INDEXED, store.findJob(job.id()).orElseThrow().status());
        service.reindex(OWNER, MATERIAL);
        assertThrows(QuotaExceededException.class, () -> service.reindex(OWNER, MATERIAL));
    }

    @Test
    void statusSemDocumentoEhNotIndexed() {
        var status = service.indexStatus(OWNER, MATERIAL);
        assertEquals("NOT_INDEXED", status.state());
        assertEquals(0, status.chunkCount());
    }

    @Test
    void metricasERetryDeFalhasTransitorias() {
        IngestionService failing = new IngestionService(store, education,
                (storageKey, maxBytes) -> {
                    throw new UnavailableException("storage fora");
                },
                new TextDocumentParser(), new DeterministicHashEmbeddingAdapter(),
                (userId, courseId, lessonId) -> new br.org.educacao.knowledge.shared
                        .application.port.out.CourseAccessPort.CourseAccess(
                        true, true, false, "PUBLISHED", false),
                (a, t, e, p) -> { }, Runnable::run, 1_000_000);
        IngestionJob job = failing.receiveValidated(UUID.randomUUID(), MATERIAL, null)
                .orElseThrow();
        assertEquals("CONTENT_UNAVAILABLE", job.failureCode());
        assertEquals(1, service.retryFailedJobs());
        assertEquals(DocumentState.INDEXED,
                store.findJob(job.id()).orElseThrow().status());
        var metrics = service.metrics();
        assertEquals(1L, metrics.indexedDocuments());
        assertTrue(metrics.jobsByStatus().containsKey("INDEXED"));
    }

    @Test
    void educationIndisponivelNaoIndexa() {
        education.unavailable = true;
        assertThrows(UnavailableException.class,
                () -> service.receiveValidated(UUID.randomUUID(), MATERIAL, null));
        assertTrue(store.candidates.isEmpty());
    }
}

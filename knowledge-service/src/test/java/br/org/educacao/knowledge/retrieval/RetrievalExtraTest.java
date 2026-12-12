package br.org.educacao.knowledge.retrieval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.knowledge.adapters.in.web.v1.ActorResolver;
import br.org.educacao.knowledge.embedding.adapters.out.DeterministicHashEmbeddingAdapter;
import br.org.educacao.knowledge.ingestion.FakeKnowledgeStore;
import br.org.educacao.knowledge.ingestion.adapters.out.parser.TextDocumentParser;
import br.org.educacao.knowledge.ingestion.application.port.out.EducationMaterialPort;
import br.org.educacao.knowledge.ingestion.application.port.out.KnowledgeStore;
import br.org.educacao.knowledge.ingestion.domain.model.Chunk;
import br.org.educacao.knowledge.ingestion.domain.model.DocumentState;
import br.org.educacao.knowledge.ingestion.domain.model.IndexedDocument;
import br.org.educacao.knowledge.retrieval.application.usecase.RetrievalService;
import br.org.educacao.knowledge.shared.application.port.out.CourseAccessPort;
import br.org.educacao.knowledge.shared.domain.exception.ForbiddenException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class RetrievalExtraTest {

    private static final UUID COURSE = UUID.randomUUID();
    private static final UUID STUDENT = UUID.randomUUID();

    private RetrievalService service(FakeKnowledgeStore store, boolean lessonBelongs) {
        EducationMaterialPort education = materialId ->
                new EducationMaterialPort.MaterialAccess(materialId, COURSE, STUDENT,
                        "VALIDATED", true, "k", "c".repeat(64), "a.md", "text/markdown",
                        10, null);
        CourseAccessPort access = (u, c, l) -> new CourseAccessPort.CourseAccess(
                true, false, true, "PUBLISHED", lessonBelongs);
        return new RetrievalService(store, new DeterministicHashEmbeddingAdapter(),
                access, education);
    }

    private void addChunk(FakeKnowledgeStore store, String locator, String text,
                          String modelVersion) {
        UUID materialId = UUID.randomUUID();
        Instant now = Instant.now();
        store.saveDocument(new IndexedDocument(materialId, 1, COURSE, null, STUDENT,
                "c".repeat(64), "k", "text/markdown", null, DocumentState.INDEXED, null,
                1, modelVersion, now, now));
        Chunk chunk = new Chunk(UUID.randomUUID(), materialId, 1, 0, locator, text);
        store.candidates.add(new KnowledgeStore.ChunkCandidate(chunk, COURSE, null,
                new DeterministicHashEmbeddingAdapter().embed(List.of(text)).get(0),
                modelVersion));
    }

    @Test
    void aulaDeOutroCursoEh403() {
        assertThrows(ForbiddenException.class, () -> service(new FakeKnowledgeStore(), false)
                .retrieve(STUDENT, COURSE, UUID.randomUUID(), null, "pergunta", 5));
    }

    @Test
    void modeloDiferenteNaoMisturaDimensoes() {
        FakeKnowledgeStore store = new FakeKnowledgeStore();
        addChunk(store, "seção: Um", "Conteúdo sobre células e mitocôndrias", "outro-modelo");
        assertTrue(service(store, true)
                .retrieve(STUDENT, COURSE, null, null, "células", 5).chunks().isEmpty());
    }

    @Test
    void queryLongaEhRejeitadaETopKMinimo() {
        FakeKnowledgeStore store = new FakeKnowledgeStore();
        addChunk(store, "seção: Um", "Conteúdo sobre células", "deterministic-hash-v1");
        assertThrows(IllegalArgumentException.class, () -> service(store, true)
                .retrieve(STUDENT, COURSE, null, null, "x".repeat(2001), 5));
        assertEquals(1, service(store, true)
                .retrieve(STUDENT, COURSE, null, null, "células", 0).chunks().size());
    }

    @Test
    void actorResolverExtraiSubject() {
        UUID actor = UUID.randomUUID();
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none")
                .subject(actor.toString()).build();
        assertEquals(actor, ActorResolver.currentUserId(new JwtAuthenticationToken(jwt)));
        assertEquals(actor, ActorResolver.currentUserId(
                new TestingAuthenticationToken(jwt, null)));
        assertThrows(IllegalArgumentException.class,
                () -> ActorResolver.currentUserId(null));
        Jwt semSubject = Jwt.withTokenValue("token").header("alg", "none")
                .claim("x", "y").build();
        assertThrows(IllegalArgumentException.class,
                () -> ActorResolver.currentUserId(new JwtAuthenticationToken(semSubject)));
    }

    @Test
    void parserVariacoes() {
        TextDocumentParser parser = new TextDocumentParser();
        assertEquals(1, parser.parse("texto".getBytes(StandardCharsets.UTF_8),
                null, "notas.txt").size());
        assertEquals(1, parser.parse("# Título\n\nCorpo"
                .getBytes(StandardCharsets.UTF_8), null, "notas.markdown").size());
        assertTrue(parser.parse("\n\n".getBytes(StandardCharsets.UTF_8),
                "text/plain", "a.txt").isEmpty());
    }
}

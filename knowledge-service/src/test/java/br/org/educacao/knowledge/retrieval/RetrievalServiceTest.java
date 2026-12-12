package br.org.educacao.knowledge.retrieval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.knowledge.embedding.adapters.out.DeterministicHashEmbeddingAdapter;
import br.org.educacao.knowledge.ingestion.FakeKnowledgeStore;
import br.org.educacao.knowledge.ingestion.application.port.out.EducationMaterialPort;
import br.org.educacao.knowledge.ingestion.application.port.out.KnowledgeStore;
import br.org.educacao.knowledge.ingestion.domain.model.Chunk;
import br.org.educacao.knowledge.ingestion.domain.model.DocumentState;
import br.org.educacao.knowledge.ingestion.domain.model.IndexedDocument;
import br.org.educacao.knowledge.retrieval.application.usecase.RetrievalService;
import br.org.educacao.knowledge.shared.application.port.out.CourseAccessPort;
import br.org.educacao.knowledge.shared.domain.exception.ForbiddenException;
import br.org.educacao.knowledge.shared.domain.exception.UnavailableException;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RetrievalServiceTest {

    private static final UUID COURSE_A = UUID.randomUUID();
    private static final UUID COURSE_B = UUID.randomUUID();
    private static final UUID ORG_A = UUID.randomUUID();
    private static final UUID ORG_B = UUID.randomUUID();
    private static final UUID STUDENT = UUID.randomUUID();

    private FakeKnowledgeStore store;
    private DeterministicHashEmbeddingAdapter embeddings;
    private Set<UUID> validMaterials;
    private boolean educationDown;
    private boolean allowed;
    private RetrievalService service;

    @BeforeEach
    void setUp() {
        store = new FakeKnowledgeStore();
        embeddings = new DeterministicHashEmbeddingAdapter();
        validMaterials = new java.util.HashSet<>();
        allowed = true;
        EducationMaterialPort education = materialId -> {
            if (educationDown) {
                throw new UnavailableException("education fora");
            }
            boolean valid = validMaterials.contains(materialId);
            return new EducationMaterialPort.MaterialAccess(materialId, COURSE_A, STUDENT,
                    valid ? "VALIDATED" : "REVOKED", valid, "k", "c".repeat(64),
                    "a.md", "text/markdown", 10, null);
        };
        CourseAccessPort courseAccess = (userId, courseId, lessonId) ->
                new CourseAccessPort.CourseAccess(allowed, false, allowed, "PUBLISHED",
                        lessonId == null);
        service = new RetrievalService(store, embeddings, courseAccess, education);
    }

    private UUID addChunk(UUID courseId, UUID organizationId, String text,
                          DocumentState state) {
        UUID materialId = UUID.randomUUID();
        Instant now = Instant.now();
        store.saveDocument(new IndexedDocument(materialId, 1, courseId, organizationId,
                STUDENT, "c".repeat(64), "k", "text/markdown", null, state, null, 1,
                embeddings.modelVersion(), now, now));
        Chunk chunk = new Chunk(UUID.randomUUID(), materialId, 1, 0, "seção: teste", text);
        store.candidates.add(new KnowledgeStore.ChunkCandidate(chunk, courseId, organizationId,
                embeddings.embed(List.of(text)).get(0), embeddings.modelVersion()));
        validMaterials.add(materialId);
        return materialId;
    }

    @Test
    void retornaFonteAutorizadaComCitacao() {
        addChunk(COURSE_A, null,
                "A fotossíntese converte luz solar em energia química nas plantas",
                DocumentState.INDEXED);
        var result = service.retrieve(STUDENT, COURSE_A, null, null,
                "o que é fotossíntese?", 5);
        assertEquals(1, result.chunks().size());
        assertEquals("seção: teste", result.chunks().get(0).locator());
        assertTrue(result.chunks().get(0).score() > 0);
    }

    @Test
    void isolamentoEntreCursos() {
        addChunk(COURSE_B, null, "Segredo do curso B sobre fotossíntese avançada",
                DocumentState.INDEXED);
        var result = service.retrieve(STUDENT, COURSE_A, null, null, "fotossíntese", 5);
        assertTrue(result.chunks().isEmpty());
    }

    @Test
    void isolamentoEntreOrganizacoes() {
        addChunk(COURSE_A, ORG_B, "Documento privado da organização B sobre mitose",
                DocumentState.INDEXED);
        assertTrue(service.retrieve(STUDENT, COURSE_A, null, ORG_A, "mitose", 5)
                .chunks().isEmpty());
        assertTrue(service.retrieve(STUDENT, COURSE_A, null, null, "mitose", 5)
                .chunks().isEmpty());
        assertEquals(1, service.retrieve(STUDENT, COURSE_A, null, ORG_B, "mitose", 5)
                .chunks().size());
    }

    @Test
    void revogadoNaoRetorna() {
        UUID materialId = addChunk(COURSE_A, null, "Conteúdo sobre gravidade e órbitas",
                DocumentState.INDEXED);
        store.revokeMaterial(materialId);
        assertTrue(service.retrieve(STUDENT, COURSE_A, null, null, "gravidade", 5)
                .chunks().isEmpty());
    }

    @Test
    void materialRevogadoNaFonteEhFiltrado() {
        UUID materialId = addChunk(COURSE_A, null, "Conteúdo sobre eletricidade estática",
                DocumentState.INDEXED);
        validMaterials.remove(materialId);
        assertTrue(service.retrieve(STUDENT, COURSE_A, null, null, "eletricidade", 5)
                .chunks().isEmpty());
    }

    @Test
    void semAcessoAoCursoEh403() {
        allowed = false;
        addChunk(COURSE_A, null, "Conteúdo sobre termodinâmica", DocumentState.INDEXED);
        assertThrows(ForbiddenException.class,
                () -> service.retrieve(STUDENT, COURSE_A, null, null, "termodinâmica", 5));
    }

    @Test
    void falhaDaFonteNaoLiberaContexto() {
        addChunk(COURSE_A, null, "Conteúdo sobre óptica geométrica", DocumentState.INDEXED);
        educationDown = true;
        assertThrows(UnavailableException.class,
                () -> service.retrieve(STUDENT, COURSE_A, null, null, "óptica", 5));
    }

    @Test
    void topKEhLimitadoEQueryValidada() {
        for (int i = 0; i < 25; i++) {
            addChunk(COURSE_A, null, "Álgebra linear matrizes vetores parte " + i,
                    DocumentState.INDEXED);
        }
        assertEquals(20, service.retrieve(STUDENT, COURSE_A, null, null,
                "álgebra matrizes", 100).chunks().size());
        assertThrows(IllegalArgumentException.class,
                () -> service.retrieve(STUDENT, COURSE_A, null, null, " ", 5));
    }

    @Test
    void semEvidenciaRetornaVazio() {
        addChunk(COURSE_A, null, "História do Brasil colonial e império",
                DocumentState.INDEXED);
        assertTrue(service.retrieve(STUDENT, COURSE_A, null, null,
                "física quântica relatividade", 5).chunks().isEmpty());
    }
}

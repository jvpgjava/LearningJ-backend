package br.org.educacao.knowledge.ingestion;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.knowledge.ingestion.adapters.out.persistence.JdbcKnowledgeStore;
import br.org.educacao.knowledge.ingestion.domain.model.Chunk;
import br.org.educacao.knowledge.ingestion.domain.model.DocumentState;
import br.org.educacao.knowledge.ingestion.domain.model.IndexedDocument;
import br.org.educacao.knowledge.ingestion.domain.model.IngestionJob;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.stubbing.Answer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

class JdbcKnowledgeStoreTest {

    private JdbcTemplate jdbc;
    private JdbcKnowledgeStore store;
    private final UUID materialId = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        jdbc = mock(JdbcTemplate.class);
        store = new JdbcKnowledgeStore(jdbc);
    }

    private ResultSet row(Map<String, Object> values) throws Exception {
        ResultSet rs = mock(ResultSet.class, org.mockito.Mockito.withSettings().lenient());
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            String column = entry.getKey();
            Object value = entry.getValue();
            when(rs.getObject(column)).thenReturn(value);
            if (value instanceof UUID uuid) {
                when(rs.getObject(eq(column), eq(UUID.class))).thenReturn(uuid);
            }
            when(rs.getString(column)).thenReturn(value == null ? null : value.toString());
            if (value instanceof Number number) {
                when(rs.getInt(column)).thenReturn(number.intValue());
                when(rs.getLong(column)).thenReturn(number.longValue());
            }
            if (value instanceof Instant instant) {
                when(rs.getTimestamp(column)).thenReturn(Timestamp.from(instant));
            }
        }
        return rs;
    }

    @SuppressWarnings("unchecked")
    private <T> Answer<List<T>> oneRow(Map<String, Object> values) {
        return invocation -> {
            RowMapper<T> mapper = invocation.getArgument(1);
            return List.of(mapper.mapRow(row(values), 0));
        };
    }

    private IndexedDocument document() {
        Instant now = Instant.now();
        return new IndexedDocument(materialId, 1, courseId, null, UUID.randomUUID(),
                "a".repeat(64), "k", "text/markdown", null, DocumentState.INDEXED, null,
                2, "deterministic-hash-v1", now, now);
    }

    @Test
    void encodeDecodeVetor() {
        float[] vector = {0.5f, -0.25f, 1.0f};
        assertArrayEquals(vector, JdbcKnowledgeStore.decode(
                JdbcKnowledgeStore.encode(vector)), 0.0001f);
        assertEquals(0, JdbcKnowledgeStore.decode("").length);
    }

    @Test
    void documentoEJobRoundTripViaMapper() throws Exception {
        Instant now = Instant.now();
        Map<String, Object> docRow = Map.ofEntries(
                Map.entry("material_id", materialId), Map.entry("revision", 1),
                Map.entry("course_id", courseId),
                Map.entry("owner_id", UUID.randomUUID()),
                Map.entry("checksum", "a".repeat(64)), Map.entry("storage_key", "k"),
                Map.entry("mime_type", "text/markdown"), Map.entry("state", "INDEXED"),
                Map.entry("chunk_count", 2), Map.entry("model_version", "m"),
                Map.entry("created_at", now), Map.entry("updated_at", now));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(materialId)))
                .thenAnswer(oneRow(docRow));
        var doc = store.findLatestDocument(materialId).orElseThrow();
        assertEquals(DocumentState.INDEXED, doc.state());

        UUID jobId = UUID.randomUUID();
        Map<String, Object> jobRow = Map.ofEntries(
                Map.entry("id", jobId), Map.entry("material_id", materialId),
                Map.entry("revision", 1), Map.entry("course_id", courseId),
                Map.entry("status", "FAILED"), Map.entry("attempt", 2),
                Map.entry("failure_code", "CONTENT_UNAVAILABLE"),
                Map.entry("created_at", now), Map.entry("updated_at", now));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(jobId)))
                .thenAnswer(oneRow(jobRow));
        var job = store.findJob(jobId).orElseThrow();
        assertEquals(2, job.attempt());
        assertEquals("CONTENT_UNAVAILABLE", job.failureCode());
    }

    @Test
    void escritaUsaParametrosPreparados() {
        store.saveDocument(document());
        store.updateDocument(document());
        Instant now = Instant.now();
        IngestionJob job = new IngestionJob(UUID.randomUUID(), materialId, 1, courseId,
                DocumentState.RECEIVED, 0, null, now, now);
        store.saveJob(job);
        store.updateJob(job);
        Chunk chunk = new Chunk(UUID.randomUUID(), materialId, 1, 0, "seção: Um", "texto");
        store.replaceChunks(materialId, 1, List.of(chunk),
                List.of(new float[] {1, 0}), "m");
        store.recordInbox(UUID.randomUUID(), "education.material.validated.v1", materialId);
        store.upsertEmbeddingModel("m", 384, "a".repeat(64));
        store.revokeMaterial(materialId);
        verify(jdbc, org.mockito.Mockito.atLeast(8)).update(anyString(), any(Object[].class));
    }

    @Test
    void consultasAgregadas() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(UUID.class)))
                .thenReturn(1);
        assertTrue(store.inboxContains(UUID.randomUUID()));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(materialId)))
                .thenReturn(3);
        assertEquals(4, store.nextRevision(materialId));
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenReturn(7L);
        assertEquals(7L, store.countDocumentsByState(DocumentState.INDEXED));
    }

    @Test
    void candidatosFiltramCursoOrganizacaoEEstadoNoSql() throws Exception {
        Instant now = Instant.now();
        UUID chunkId = UUID.randomUUID();
        Map<String, Object> row = Map.ofEntries(
                Map.entry("id", chunkId), Map.entry("material_id", materialId),
                Map.entry("revision", 1), Map.entry("ordinal", 0),
                Map.entry("locator", "seção: Um"), Map.entry("text", "texto"),
                Map.entry("embedding", "1.0 0.0"), Map.entry("model_version", "m"),
                Map.entry("course_id", courseId));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(courseId), eq(null), eq(null)))
                .thenAnswer(invocation -> {
                    String sql = invocation.getArgument(0);
                    assertTrue(sql.contains("d.course_id = ?"));
                    assertTrue(sql.contains("d.state = 'INDEXED'"));
                    assertTrue(sql.contains("organization_id"));
                    RowMapper<?> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(row(row), 0));
                });
        var candidates = store.listCandidates(courseId, null);
        assertEquals(1, candidates.size());
        assertArrayEquals(new float[] {1, 0}, candidates.get(0).embedding(), 0.001f);
        assertEquals(now.getClass(), Instant.class);
    }
}

package br.org.educacao.knowledge.ingestion.adapters.out.persistence;

import br.org.educacao.knowledge.ingestion.application.port.out.KnowledgeStore;
import br.org.educacao.knowledge.ingestion.domain.model.Chunk;
import br.org.educacao.knowledge.ingestion.domain.model.DocumentState;
import br.org.educacao.knowledge.ingestion.domain.model.IndexedDocument;
import br.org.educacao.knowledge.ingestion.domain.model.IngestionJob;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcKnowledgeStore implements KnowledgeStore {

    private final JdbcTemplate jdbc;

    public JdbcKnowledgeStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean inboxContains(UUID eventId) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM inbox WHERE event_id = ?", Integer.class, eventId);
        return count != null && count > 0;
    }

    @Override
    public void recordInbox(UUID eventId, String eventType, UUID aggregateId) {
        jdbc.update("""
                INSERT INTO inbox (event_id, event_type, aggregate_id, processed_at)
                VALUES (?, ?, ?, now())
                ON CONFLICT (event_id) DO NOTHING
                """, eventId, eventType, aggregateId);
    }

    @Override
    public Optional<IndexedDocument> findLatestDocument(UUID materialId) {
        return jdbc.query("""
                SELECT * FROM indexed_document WHERE material_id = ?
                ORDER BY revision DESC LIMIT 1
                """, JdbcKnowledgeStore::mapDocument, materialId).stream().findFirst();
    }

    @Override
    public Optional<IndexedDocument> findDocument(UUID materialId, int revision) {
        return jdbc.query("""
                SELECT * FROM indexed_document WHERE material_id = ? AND revision = ?
                """, JdbcKnowledgeStore::mapDocument, materialId, revision).stream().findFirst();
    }

    @Override
    public int nextRevision(UUID materialId) {
        Integer max = jdbc.queryForObject("""
                SELECT COALESCE(max(revision), 0) FROM indexed_document WHERE material_id = ?
                """, Integer.class, materialId);
        return (max == null ? 0 : max) + 1;
    }

    @Override
    public void saveDocument(IndexedDocument d) {
        jdbc.update("""
                INSERT INTO indexed_document (material_id, revision, course_id,
                    organization_id, owner_id, checksum, storage_key, mime_type, license,
                    state, failure_code, chunk_count, model_version, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, d.materialId(), d.revision(), d.courseId(), d.organizationId(), d.ownerId(),
                d.checksum(), d.storageKey(), d.mimeType(), d.license(), d.state().name(),
                d.failureCode(), d.chunkCount(), d.modelVersion(),
                Timestamp.from(d.createdAt()), Timestamp.from(d.updatedAt()));
    }

    @Override
    public void updateDocument(IndexedDocument d) {
        jdbc.update("""
                UPDATE indexed_document SET course_id = ?, organization_id = ?, owner_id = ?,
                    checksum = ?, storage_key = ?, mime_type = ?, license = ?, state = ?,
                    failure_code = ?, chunk_count = ?, model_version = ?, updated_at = ?
                WHERE material_id = ? AND revision = ?
                """, d.courseId(), d.organizationId(), d.ownerId(), d.checksum(), d.storageKey(),
                d.mimeType(), d.license(), d.state().name(), d.failureCode(), d.chunkCount(),
                d.modelVersion(), Timestamp.from(d.updatedAt()), d.materialId(), d.revision());
    }

    @Override
    public Optional<IngestionJob> findJob(UUID jobId) {
        return jdbc.query("SELECT * FROM ingestion_job WHERE id = ?",
                JdbcKnowledgeStore::mapJob, jobId).stream().findFirst();
    }

    @Override
    public Optional<IngestionJob> findActiveJob(UUID materialId) {
        return jdbc.query("""
                SELECT * FROM ingestion_job WHERE material_id = ?
                  AND status IN ('RECEIVED', 'EXTRACTING', 'EMBEDDING')
                ORDER BY created_at DESC LIMIT 1
                """, JdbcKnowledgeStore::mapJob, materialId).stream().findFirst();
    }

    @Override
    public Optional<IngestionJob> findLatestJob(UUID materialId) {
        return jdbc.query("""
                SELECT * FROM ingestion_job WHERE material_id = ?
                ORDER BY created_at DESC LIMIT 1
                """, JdbcKnowledgeStore::mapJob, materialId).stream().findFirst();
    }

    @Override
    public void saveJob(IngestionJob j) {
        jdbc.update("""
                INSERT INTO ingestion_job (id, material_id, revision, course_id, status,
                    attempt, failure_code, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, j.id(), j.materialId(), j.revision(), j.courseId(), j.status().name(),
                j.attempt(), j.failureCode(), Timestamp.from(j.createdAt()),
                Timestamp.from(j.updatedAt()));
    }

    @Override
    public void updateJob(IngestionJob j) {
        jdbc.update("""
                UPDATE ingestion_job SET status = ?, attempt = ?, failure_code = ?,
                    updated_at = ? WHERE id = ?
                """, j.status().name(), j.attempt(), j.failureCode(),
                Timestamp.from(j.updatedAt()), j.id());
    }

    @Override
    public long countJobsSince(UUID materialId, Instant since) {
        Long count = jdbc.queryForObject("""
                SELECT count(*) FROM ingestion_job
                WHERE material_id = ? AND created_at >= ?
                """, Long.class, materialId, Timestamp.from(since));
        return count == null ? 0 : count;
    }

    @Override
    public List<IngestionJob> listFailedJobs(int limit) {
        return jdbc.query("""
                SELECT * FROM ingestion_job WHERE status = 'FAILED'
                ORDER BY updated_at ASC LIMIT ?
                """, JdbcKnowledgeStore::mapJob, limit);
    }

    @Override
    public void replaceChunks(UUID materialId, int revision, List<Chunk> chunks,
                              List<float[]> embeddings, String modelVersion) {
        deleteChunks(materialId, revision);
        for (int i = 0; i < chunks.size(); i++) {
            Chunk chunk = chunks.get(i);
            jdbc.update("""
                    INSERT INTO document_chunk (id, material_id, revision, ordinal, locator,
                        text, embedding, model_version)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, chunk.id(), chunk.materialId(), chunk.revision(), chunk.ordinal(),
                    chunk.locator(), chunk.text(), encode(embeddings.get(i)), modelVersion);
        }
    }

    @Override
    public void deleteChunks(UUID materialId, int revision) {
        jdbc.update("DELETE FROM document_chunk WHERE material_id = ? AND revision = ?",
                materialId, revision);
    }

    @Override
    public int deleteChunksOfRevoked() {
        return jdbc.update("""
                DELETE FROM document_chunk c USING indexed_document d
                WHERE c.material_id = d.material_id AND c.revision = d.revision
                  AND d.state = 'REVOKED'
                """);
    }

    @Override
    public int revokeMaterial(UUID materialId) {
        jdbc.update("""
                UPDATE ingestion_job SET status = 'REVOKED', failure_code = 'REVOKED',
                    updated_at = now()
                WHERE material_id = ? AND status IN ('RECEIVED', 'EXTRACTING', 'EMBEDDING')
                """, materialId);
        return jdbc.update("""
                UPDATE indexed_document SET state = 'REVOKED', failure_code = 'REVOKED',
                    chunk_count = 0, updated_at = now()
                WHERE material_id = ? AND state <> 'REVOKED'
                """, materialId);
    }

    @Override
    public List<ChunkCandidate> listCandidates(UUID courseId, UUID organizationId) {
        return jdbc.query("""
                SELECT c.id, c.material_id, c.revision, c.ordinal, c.locator, c.text,
                       c.embedding, c.model_version, d.course_id, d.organization_id
                FROM document_chunk c
                JOIN indexed_document d
                  ON d.material_id = c.material_id AND d.revision = c.revision
                WHERE d.course_id = ? AND d.state = 'INDEXED'
                  AND d.revision = (SELECT max(d2.revision) FROM indexed_document d2
                                    WHERE d2.material_id = d.material_id
                                      AND d2.state = 'INDEXED')
                  AND ((?::uuid IS NULL AND d.organization_id IS NULL)
                       OR d.organization_id = ?::uuid)
                """, (rs, row) -> new ChunkCandidate(
                        new Chunk(rs.getObject("id", UUID.class),
                                rs.getObject("material_id", UUID.class),
                                rs.getInt("revision"), rs.getInt("ordinal"),
                                rs.getString("locator"), rs.getString("text")),
                        rs.getObject("course_id", UUID.class),
                        rs.getObject("organization_id", UUID.class),
                        decode(rs.getString("embedding")),
                        rs.getString("model_version")),
                courseId, organizationId, organizationId);
    }

    @Override
    public Map<String, Long> jobCountsByStatus() {
        return jdbc.query("SELECT status, count(*) AS total FROM ingestion_job GROUP BY status",
                (rs, row) -> Map.entry(rs.getString("status"), rs.getLong("total")))
                .stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @Override
    public long countDocumentsByState(DocumentState state) {
        Long count = jdbc.queryForObject(
                "SELECT count(*) FROM indexed_document WHERE state = ?",
                Long.class, state.name());
        return count == null ? 0 : count;
    }

    @Override
    public Optional<Instant> oldestActiveJobCreatedAt() {
        Timestamp oldest = jdbc.queryForObject("""
                SELECT min(created_at) FROM ingestion_job
                WHERE status IN ('RECEIVED', 'EXTRACTING', 'EMBEDDING')
                """, Timestamp.class);
        return Optional.ofNullable(oldest).map(Timestamp::toInstant);
    }

    @Override
    public void upsertEmbeddingModel(String modelVersion, int dimension, String checksum) {
        jdbc.update("""
                INSERT INTO embedding_model (model_version, dimension, checksum)
                VALUES (?, ?, ?)
                ON CONFLICT (model_version) DO UPDATE
                    SET dimension = EXCLUDED.dimension, checksum = EXCLUDED.checksum
                """, modelVersion, dimension, checksum);
    }

    public static String encode(float[] vector) {
        StringBuilder builder = new StringBuilder(vector.length * 8);
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                builder.append(' ');
            }
            builder.append(Float.toString(vector[i]));
        }
        return builder.toString();
    }

    public static float[] decode(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return new float[0];
        }
        String[] parts = encoded.split(" ");
        float[] vector = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            vector[i] = Float.parseFloat(parts[i]);
        }
        return vector;
    }

    private static IndexedDocument mapDocument(ResultSet rs, int row) throws SQLException {
        return new IndexedDocument(
                rs.getObject("material_id", UUID.class), rs.getInt("revision"),
                rs.getObject("course_id", UUID.class),
                rs.getObject("organization_id", UUID.class),
                rs.getObject("owner_id", UUID.class), rs.getString("checksum"),
                rs.getString("storage_key"), rs.getString("mime_type"),
                rs.getString("license"), DocumentState.valueOf(rs.getString("state")),
                rs.getString("failure_code"), rs.getInt("chunk_count"),
                rs.getString("model_version"),
                rs.getTimestamp("created_at").toInstant(),
                rs.getTimestamp("updated_at").toInstant());
    }

    private static IngestionJob mapJob(ResultSet rs, int row) throws SQLException {
        return new IngestionJob(
                rs.getObject("id", UUID.class), rs.getObject("material_id", UUID.class),
                rs.getInt("revision"), rs.getObject("course_id", UUID.class),
                DocumentState.valueOf(rs.getString("status")), rs.getInt("attempt"),
                rs.getString("failure_code"),
                rs.getTimestamp("created_at").toInstant(),
                rs.getTimestamp("updated_at").toInstant());
    }
}

package br.org.educacao.ai.generation.adapters.out.persistence;

import br.org.educacao.ai.generation.application.port.out.GenerationStore;
import br.org.educacao.ai.generation.domain.model.GenerationJob;
import br.org.educacao.ai.generation.domain.model.GenerationKind;
import br.org.educacao.ai.generation.domain.model.JobStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcGenerationStore implements GenerationStore {

    private static final String COLUMNS = "id, owner_id, kind, status, topic, difficulty, "
            + "language, prompt_version, provider, model, fallback, output_json::text AS output_json, "
            + "answer_key_json::text AS answer_key_json, error_code, idempotency_key, request_hash, "
            + "imported_id, reviewed_by, reviewed_at, created_at, updated_at";

    private static final RowMapper<GenerationJob> MAPPER = (rs, n) -> new GenerationJob(
            uuid(rs, "id"), uuid(rs, "owner_id"),
            GenerationKind.valueOf(rs.getString("kind")),
            JobStatus.valueOf(rs.getString("status")), rs.getString("topic"),
            rs.getString("difficulty"), rs.getString("language"),
            rs.getString("prompt_version"), rs.getString("provider"), rs.getString("model"),
            rs.getBoolean("fallback"), rs.getString("output_json"),
            rs.getString("answer_key_json"), rs.getString("error_code"),
            rs.getString("idempotency_key"), rs.getString("request_hash"),
            uuid(rs, "imported_id"), uuid(rs, "reviewed_by"), instant(rs, "reviewed_at"),
            instant(rs, "created_at"), instant(rs, "updated_at"));

    private final JdbcTemplate jdbc;

    public JdbcGenerationStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(GenerationJob job) {
        jdbc.update("""
                INSERT INTO ai_generation_job (id, owner_id, kind, status, topic, difficulty,
                    language, prompt_version, provider, model, fallback, output_json,
                    answer_key_json, error_code, idempotency_key, request_hash, imported_id,
                    reviewed_by, reviewed_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?, ?, ?, ?, ?, ?, ?, ?)
                """, params(job));
    }

    @Override
    public void update(GenerationJob job) {
        jdbc.update("""
                UPDATE ai_generation_job SET status = ?, provider = ?, model = ?, fallback = ?,
                    output_json = ?::jsonb, answer_key_json = ?::jsonb, error_code = ?,
                    imported_id = ?, reviewed_by = ?, reviewed_at = ?, updated_at = ?
                WHERE id = ?
                """, job.status().name(), job.provider(), job.model(), job.fallback(),
                job.outputJson(), job.answerKeyJson(), job.errorCode(), job.importedId(),
                job.reviewedBy(), timestamp(job.reviewedAt()), timestamp(job.updatedAt()),
                job.id());
    }

    @Override
    public Optional<GenerationJob> findById(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM ai_generation_job WHERE id = ?",
                MAPPER, id).stream().findFirst();
    }

    @Override
    public Optional<GenerationJob> findByIdempotency(UUID ownerId, String idempotencyKey) {
        return jdbc.query("SELECT " + COLUMNS + " FROM ai_generation_job "
                        + "WHERE owner_id = ? AND idempotency_key = ?",
                MAPPER, ownerId, idempotencyKey).stream().findFirst();
    }

    @Override
    public List<GenerationJob> listByOwner(UUID ownerId, int limit) {
        return jdbc.query("SELECT " + COLUMNS + " FROM ai_generation_job WHERE owner_id = ? "
                + "ORDER BY created_at DESC LIMIT ?", MAPPER, ownerId, limit);
    }

    private Object[] params(GenerationJob job) {
        return new Object[]{job.id(), job.ownerId(), job.kind().name(), job.status().name(),
                job.topic(), job.difficulty(), job.language(), job.promptVersion(),
                job.provider(), job.model(), job.fallback(), job.outputJson(),
                job.answerKeyJson(), job.errorCode(), job.idempotencyKey(), job.requestHash(),
                job.importedId(), job.reviewedBy(), timestamp(job.reviewedAt()),
                timestamp(job.createdAt()), timestamp(job.updatedAt())};
    }

    private static UUID uuid(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : (UUID) value;
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }
}

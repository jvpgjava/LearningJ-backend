package br.org.educacao.education.challenge.adapters.out.persistence;

import br.org.educacao.education.challenge.application.port.out.ChallengeStore;
import br.org.educacao.education.challenge.domain.model.Challenge;
import br.org.educacao.education.challenge.domain.model.ChallengeVersion;
import br.org.educacao.education.challenge.domain.model.ImportedDraft;
import br.org.educacao.education.challenge.domain.model.RunnerJob;
import br.org.educacao.education.challenge.domain.model.Submission;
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
public class JdbcChallengeStore implements ChallengeStore {

    private static final RowMapper<Challenge> CHALLENGE = (rs, n) -> new Challenge(
            uuid(rs, "id"), uuid(rs, "owner_id"), rs.getString("status"),
            rs.getInt("current_version"), integer(rs, "published_version"),
            rs.getString("validation_status"), integer(rs, "validated_version"),
            uuid(rs, "reviewed_by"), instant(rs, "reviewed_at"), instant(rs, "created_at"),
            instant(rs, "updated_at"));

    private static final RowMapper<ChallengeVersion> VERSION = (rs, n) -> new ChallengeVersion(
            uuid(rs, "id"), uuid(rs, "challenge_id"), rs.getInt("version"),
            rs.getString("title"), rs.getString("difficulty"), rs.getString("tags"),
            rs.getString("objectives"), rs.getString("statement"),
            rs.getString("constraints_json"), rs.getString("input_contract"),
            rs.getString("output_contract"), rs.getString("examples"),
            rs.getString("starter_code"), rs.getString("reference_solution"),
            rs.getString("public_tests"), rs.getString("hidden_tests"),
            rs.getString("expected_complexity"), rs.getString("hints"),
            rs.getString("rationale"), rs.getInt("time_limit_ms"),
            rs.getInt("memory_limit_mb"), rs.getInt("max_code_bytes"),
            uuid(rs, "created_by"), instant(rs, "created_at"));

    private static final String VERSION_COLUMNS = "id, challenge_id, version, title, difficulty, "
            + "tags::text AS tags, objectives::text AS objectives, statement, "
            + "constraints_json::text AS constraints_json, input_contract, output_contract, "
            + "examples::text AS examples, starter_code::text AS starter_code, "
            + "reference_solution::text AS reference_solution, "
            + "public_tests::text AS public_tests, hidden_tests::text AS hidden_tests, "
            + "expected_complexity, hints::text AS hints, rationale, time_limit_ms, "
            + "memory_limit_mb, max_code_bytes, created_by, created_at";

    private static final RowMapper<Submission> SUBMISSION = (rs, n) -> new Submission(
            uuid(rs, "id"), uuid(rs, "challenge_id"), rs.getInt("challenge_version"),
            uuid(rs, "user_id"), rs.getString("language"), rs.getString("code"),
            rs.getString("status"), rs.getString("verdict"), rs.getString("stdout"),
            rs.getString("stderr"), longValue(rs, "runtime_ms"), longValue(rs, "memory_kb"),
            rs.getString("test_results"), rs.getString("idempotency_key"),
            rs.getString("request_hash"), instant(rs, "created_at"), instant(rs, "updated_at"));

    private static final String SUBMISSION_COLUMNS = "id, challenge_id, challenge_version, "
            + "user_id, language, code, status, verdict, stdout, stderr, runtime_ms, memory_kb, "
            + "test_results::text AS test_results, idempotency_key, request_hash, created_at, "
            + "updated_at";

    private static final RowMapper<RunnerJob> RUNNER_JOB = (rs, n) -> new RunnerJob(
            uuid(rs, "job_ref"), rs.getString("purpose"), uuid(rs, "challenge_id"),
            rs.getInt("challenge_version"), uuid(rs, "submission_id"), rs.getString("status"),
            rs.getString("result_hash"), instant(rs, "expires_at"), instant(rs, "claimed_at"),
            instant(rs, "created_at"));

    private static final RowMapper<ImportedDraft> DRAFT = (rs, n) -> new ImportedDraft(
            uuid(rs, "id"), uuid(rs, "owner_id"), uuid(rs, "generation_job_id"),
            rs.getString("kind"), rs.getString("content"), rs.getString("answer_key"),
            rs.getString("status"), uuid(rs, "challenge_id"), instant(rs, "created_at"));

    private static final String DRAFT_COLUMNS = "id, owner_id, generation_job_id, kind, "
            + "content::text AS content, answer_key::text AS answer_key, status, challenge_id, "
            + "created_at";

    private final JdbcTemplate jdbc;

    public JdbcChallengeStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void saveChallenge(Challenge c) {
        jdbc.update("""
                INSERT INTO challenge (id, owner_id, status, current_version, published_version,
                    validation_status, validated_version, reviewed_by, reviewed_at, created_at,
                    updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, c.id(), c.ownerId(), c.status(), c.currentVersion(), c.publishedVersion(),
                c.validationStatus(), c.validatedVersion(), c.reviewedBy(),
                timestamp(c.reviewedAt()), timestamp(c.createdAt()), timestamp(c.updatedAt()));
    }

    @Override
    public void updateChallenge(Challenge c) {
        jdbc.update("""
                UPDATE challenge SET status = ?, current_version = ?, published_version = ?,
                    validation_status = ?, validated_version = ?, reviewed_by = ?,
                    reviewed_at = ?, updated_at = ?
                WHERE id = ?
                """, c.status(), c.currentVersion(), c.publishedVersion(), c.validationStatus(),
                c.validatedVersion(), c.reviewedBy(), timestamp(c.reviewedAt()),
                timestamp(c.updatedAt()), c.id());
    }

    @Override
    public Optional<Challenge> findChallenge(UUID id) {
        return jdbc.query("SELECT * FROM challenge WHERE id = ?", CHALLENGE, id)
                .stream().findFirst();
    }

    @Override
    public List<Challenge> listPublished(int limit) {
        return jdbc.query("SELECT * FROM challenge WHERE status = 'PUBLISHED' "
                + "ORDER BY updated_at DESC LIMIT ?", CHALLENGE, limit);
    }

    @Override
    public List<Challenge> listByOwner(UUID ownerId, int limit) {
        return jdbc.query("SELECT * FROM challenge WHERE owner_id = ? "
                + "ORDER BY updated_at DESC LIMIT ?", CHALLENGE, ownerId, limit);
    }

    @Override
    public void saveVersion(ChallengeVersion v) {
        jdbc.update("""
                INSERT INTO challenge_version (id, challenge_id, version, title, difficulty, tags,
                    objectives, statement, constraints_json, input_contract, output_contract,
                    examples, starter_code, reference_solution, public_tests, hidden_tests,
                    expected_complexity, hints, rationale, time_limit_ms, memory_limit_mb,
                    max_code_bytes, created_by, created_at)
                VALUES (?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?, ?::jsonb, ?, ?, ?::jsonb, ?::jsonb,
                    ?::jsonb, ?::jsonb, ?::jsonb, ?, ?::jsonb, ?, ?, ?, ?, ?, ?)
                """, v.id(), v.challengeId(), v.version(), v.title(), v.difficulty(), v.tagsJson(),
                v.objectivesJson(), v.statement(), v.constraintsJson(), v.inputContract(),
                v.outputContract(), v.examplesJson(), v.starterCodeJson(),
                v.referenceSolutionJson(), v.publicTestsJson(), v.hiddenTestsJson(),
                v.expectedComplexity(), v.hintsJson(), v.rationale(), v.timeLimitMs(),
                v.memoryLimitMb(), v.maxCodeBytes(), v.createdBy(), timestamp(v.createdAt()));
    }

    @Override
    public Optional<ChallengeVersion> findVersion(UUID challengeId, int version) {
        return jdbc.query("SELECT " + VERSION_COLUMNS + " FROM challenge_version "
                        + "WHERE challenge_id = ? AND version = ?", VERSION, challengeId, version)
                .stream().findFirst();
    }

    @Override
    public void saveSubmission(Submission s) {
        jdbc.update("""
                INSERT INTO challenge_submission (id, challenge_id, challenge_version, user_id,
                    language, code, status, verdict, stdout, stderr, runtime_ms, memory_kb,
                    test_results, idempotency_key, request_hash, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?)
                """, s.id(), s.challengeId(), s.challengeVersion(), s.userId(), s.language(),
                s.code(), s.status(), s.verdict(), s.stdout(), s.stderr(), s.runtimeMs(),
                s.memoryKb(), s.testResultsJson(), s.idempotencyKey(), s.requestHash(),
                timestamp(s.createdAt()), timestamp(s.updatedAt()));
    }

    @Override
    public void updateSubmission(Submission s) {
        jdbc.update("""
                UPDATE challenge_submission SET status = ?, verdict = ?, stdout = ?, stderr = ?,
                    runtime_ms = ?, memory_kb = ?, test_results = ?::jsonb, updated_at = ?
                WHERE id = ?
                """, s.status(), s.verdict(), s.stdout(), s.stderr(), s.runtimeMs(), s.memoryKb(),
                s.testResultsJson(), timestamp(s.updatedAt()), s.id());
    }

    @Override
    public Optional<Submission> findSubmission(UUID id) {
        return jdbc.query("SELECT " + SUBMISSION_COLUMNS + " FROM challenge_submission "
                + "WHERE id = ?", SUBMISSION, id).stream().findFirst();
    }

    @Override
    public Optional<Submission> findSubmissionByIdempotency(UUID userId, String key) {
        return jdbc.query("SELECT " + SUBMISSION_COLUMNS + " FROM challenge_submission "
                        + "WHERE user_id = ? AND idempotency_key = ?", SUBMISSION, userId, key)
                .stream().findFirst();
    }

    @Override
    public List<Submission> listSubmissionsByUser(UUID userId, int limit) {
        return jdbc.query("SELECT " + SUBMISSION_COLUMNS + " FROM challenge_submission "
                + "WHERE user_id = ? ORDER BY created_at DESC LIMIT ?", SUBMISSION, userId, limit);
    }

    @Override
    public long countQueuedSubmissions(UUID userId) {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM challenge_submission "
                + "WHERE user_id = ? AND status IN ('QUEUED', 'RUNNING')", Long.class, userId);
        return count == null ? 0 : count;
    }

    @Override
    public void saveRunnerJob(RunnerJob job) {
        jdbc.update("""
                INSERT INTO runner_job (job_ref, purpose, challenge_id, challenge_version,
                    submission_id, status, result_hash, expires_at, claimed_at, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, job.jobRef(), job.purpose(), job.challengeId(), job.challengeVersion(),
                job.submissionId(), job.status(), job.resultHash(), timestamp(job.expiresAt()),
                timestamp(job.claimedAt()), timestamp(job.createdAt()));
    }

    @Override
    public void updateRunnerJob(RunnerJob job) {
        jdbc.update("UPDATE runner_job SET status = ?, result_hash = ?, claimed_at = ? "
                        + "WHERE job_ref = ?",
                job.status(), job.resultHash(), timestamp(job.claimedAt()), job.jobRef());
    }

    @Override
    public Optional<RunnerJob> findRunnerJob(UUID jobRef) {
        return jdbc.query("SELECT * FROM runner_job WHERE job_ref = ?", RUNNER_JOB, jobRef)
                .stream().findFirst();
    }

    @Override
    public void saveImportedDraft(ImportedDraft draft) {
        jdbc.update("""
                INSERT INTO ai_imported_draft (id, owner_id, generation_job_id, kind, content,
                    answer_key, status, challenge_id, created_at)
                VALUES (?, ?, ?, ?, ?::jsonb, ?::jsonb, ?, ?, ?)
                """, draft.id(), draft.ownerId(), draft.generationJobId(), draft.kind(),
                draft.contentJson(), draft.answerKeyJson(), draft.status(), draft.challengeId(),
                timestamp(draft.createdAt()));
    }

    @Override
    public Optional<ImportedDraft> findImportedDraftByGenerationJob(UUID generationJobId) {
        return jdbc.query("SELECT " + DRAFT_COLUMNS + " FROM ai_imported_draft "
                        + "WHERE generation_job_id = ?", DRAFT, generationJobId)
                .stream().findFirst();
    }

    @Override
    public List<ImportedDraft> listImportedDrafts(UUID ownerId, int limit) {
        return jdbc.query("SELECT " + DRAFT_COLUMNS + " FROM ai_imported_draft "
                + "WHERE owner_id = ? ORDER BY created_at DESC LIMIT ?", DRAFT, ownerId, limit);
    }

    private static UUID uuid(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : (UUID) value;
    }

    private static Integer integer(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).intValue();
    }

    private static Long longValue(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).longValue();
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }
}

package br.org.educacao.education.challenge.application.usecase;

import br.org.educacao.education.challenge.application.port.out.ChallengeStore;
import br.org.educacao.education.challenge.domain.model.Challenge;
import br.org.educacao.education.challenge.domain.model.ChallengeVersion;
import br.org.educacao.education.challenge.domain.model.ImportedDraft;
import br.org.educacao.education.challenge.domain.model.RunnerJob;
import br.org.educacao.education.challenge.domain.model.Submission;
import br.org.educacao.education.shared.application.port.out.AuthorizationPort;
import br.org.educacao.education.shared.application.port.out.OutboxPort;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import br.org.educacao.education.shared.domain.exception.UnavailableException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Desafios (E09): catálogo original com testes ocultos e solução de
 * referência privados, versão imutável, revisão humana e publicação
 * somente após validação no runner. Enquanto o gate R04 não passar em
 * host isolado, {@code learningj.challenges.execution-enabled=false}
 * bloqueia validação, publicação e submissões com 503 honesto
 * ({@code challenge_execution_disabled}) — nenhum resultado é fingido.
 */
@Service
public class ChallengeService {

    public static final String EXECUTION_DISABLED = "challenge_execution_disabled";
    static final int STDOUT_LIMIT_BYTES = 65536;
    private static final Set<String> VERDICTS = Set.of("ACCEPTED", "WRONG_ANSWER",
            "COMPILE_ERROR", "RUNTIME_ERROR", "TIME_LIMIT", "MEMORY_LIMIT", "INTERNAL_ERROR");

    public record ChallengeView(Challenge challenge, ChallengeVersion version) {
    }

    public record RunnerPayload(RunnerJob job, String language, String code,
                                ChallengeVersion version) {
    }

    public record RunnerResult(String verdict, String stdout, String stderr, Long runtimeMs,
                               Long memoryKb, String testResultsJson) {
    }

    private final ChallengeStore store;
    private final AuthorizationPort authorization;
    private final OutboxPort outbox;
    private final ChallengeContentParser parser;
    private final boolean executionEnabled;
    private final int jobTtlMinutes;
    private final int maxQueuedPerUser;
    private final ObjectMapper mapper = new ObjectMapper();

    public ChallengeService(ChallengeStore store, AuthorizationPort authorization,
                            OutboxPort outbox, ChallengeContentParser parser,
                            @Value("${learningj.challenges.execution-enabled:false}")
                            boolean executionEnabled,
                            @Value("${learningj.challenges.job-ttl-minutes:10}")
                            int jobTtlMinutes,
                            @Value("${learningj.challenges.max-queued-per-user:3}")
                            int maxQueuedPerUser) {
        this.store = store;
        this.authorization = authorization;
        this.outbox = outbox;
        this.parser = parser;
        this.executionEnabled = executionEnabled;
        this.jobTtlMinutes = jobTtlMinutes;
        this.maxQueuedPerUser = maxQueuedPerUser;
    }

    public boolean executionEnabled() {
        return executionEnabled;
    }

    public ChallengeView create(UUID actorId, JsonNode content, Integer timeLimitMs,
                                Integer memoryLimitMb, Integer maxCodeBytes) {
        requireManage(actorId);
        Instant now = Instant.now();
        Challenge challenge = new Challenge(UUID.randomUUID(), actorId, "DRAFT", 1, null,
                "NOT_VALIDATED", null, null, null, now, now);
        ChallengeVersion version = parser.parse(challenge.id(), 1, actorId, content,
                timeLimitMs, memoryLimitMb, maxCodeBytes);
        store.saveChallenge(challenge);
        store.saveVersion(version);
        outbox.publish(challenge.id(), "challenge", "education.challenge.created.v1",
                "{\"challengeId\":\"" + challenge.id() + "\",\"version\":1}");
        return new ChallengeView(challenge, version);
    }

    public ChallengeView update(UUID actorId, UUID challengeId, JsonNode content,
                                Integer timeLimitMs, Integer memoryLimitMb, Integer maxCodeBytes) {
        requireManage(actorId);
        Challenge challenge = ownChallenge(actorId, challengeId);
        int nextVersion = challenge.currentVersion() + 1;
        ChallengeVersion version = parser.parse(challengeId, nextVersion, actorId, content,
                timeLimitMs, memoryLimitMb, maxCodeBytes);
        store.saveVersion(version);
        Challenge updated = challenge.newVersion(nextVersion, Instant.now());
        if ("APPROVED".equals(updated.status()) || "REJECTED".equals(updated.status())) {
            updated = updated.withStatus("DRAFT", Instant.now());
        }
        store.updateChallenge(updated);
        return new ChallengeView(updated, version);
    }

    public List<ChallengeView> listPublished(int limit) {
        return store.listPublished(clamp(limit)).stream()
                .map(challenge -> new ChallengeView(challenge,
                        version(challenge.id(), challenge.publishedVersion())))
                .toList();
    }

    public ChallengeView getPublished(UUID challengeId) {
        Challenge challenge = store.findChallenge(challengeId)
                .filter(c -> "PUBLISHED".equals(c.status()))
                .orElseThrow(() -> new NotFoundException("desafio não encontrado"));
        return new ChallengeView(challenge, version(challengeId, challenge.publishedVersion()));
    }

    public List<ChallengeView> listMine(UUID actorId, int limit) {
        requireManage(actorId);
        return store.listByOwner(actorId, clamp(limit)).stream()
                .map(challenge -> new ChallengeView(challenge,
                        version(challenge.id(), challenge.currentVersion())))
                .toList();
    }

    public ChallengeView getForManage(UUID actorId, UUID challengeId) {
        requireManage(actorId);
        Challenge challenge = store.findChallenge(challengeId)
                .orElseThrow(() -> new NotFoundException("desafio não encontrado"));
        if (!challenge.ownerId().equals(actorId) && !"IN_REVIEW".equals(challenge.status())) {
            throw new NotFoundException("desafio não encontrado");
        }
        return new ChallengeView(challenge, version(challengeId, challenge.currentVersion()));
    }

    public ChallengeView submitReview(UUID actorId, UUID challengeId) {
        requireManage(actorId);
        Challenge challenge = ownChallenge(actorId, challengeId);
        if (!"DRAFT".equals(challenge.status()) && !"REJECTED".equals(challenge.status())) {
            throw new ConflictException("invalid_challenge_state",
                    "somente rascunho pode ir para revisão");
        }
        Challenge updated = challenge.withStatus("IN_REVIEW", Instant.now());
        store.updateChallenge(updated);
        return new ChallengeView(updated, version(challengeId, updated.currentVersion()));
    }

    public ChallengeView review(UUID actorId, UUID challengeId, boolean approve) {
        requireManage(actorId);
        Challenge challenge = store.findChallenge(challengeId)
                .orElseThrow(() -> new NotFoundException("desafio não encontrado"));
        if (challenge.ownerId().equals(actorId)) {
            throw new ForbiddenException("autor não revisa o próprio desafio");
        }
        if (!"IN_REVIEW".equals(challenge.status())) {
            throw new ConflictException("invalid_challenge_state",
                    "desafio não está em revisão");
        }
        Challenge updated = challenge.reviewed(approve ? "APPROVED" : "REJECTED", actorId,
                Instant.now());
        store.updateChallenge(updated);
        return new ChallengeView(updated, version(challengeId, updated.currentVersion()));
    }

    public RunnerJob requestValidation(UUID actorId, UUID challengeId) {
        requireExecutionEnabled();
        requireManage(actorId);
        Challenge challenge = store.findChallenge(challengeId)
                .orElseThrow(() -> new NotFoundException("desafio não encontrado"));
        if (!challenge.ownerId().equals(actorId) && !"IN_REVIEW".equals(challenge.status())
                && !"APPROVED".equals(challenge.status())) {
            throw new NotFoundException("desafio não encontrado");
        }
        RunnerJob job = newRunnerJob("VALIDATION", challenge, null);
        store.saveRunnerJob(job);
        store.updateChallenge(challenge.validation("PENDING", null, Instant.now()));
        outbox.publish(challenge.id(), "challenge", "education.challenge.validation_requested.v1",
                "{\"challengeId\":\"" + challenge.id() + "\",\"jobRef\":\""
                        + job.jobRef() + "\"}");
        return job;
    }

    public ChallengeView publish(UUID actorId, UUID challengeId) {
        requireExecutionEnabled();
        requireManage(actorId);
        Challenge challenge = ownChallenge(actorId, challengeId);
        if (!"APPROVED".equals(challenge.status())) {
            throw new ConflictException("invalid_challenge_state",
                    "publicação exige revisão humana aprovada");
        }
        if (!"PASSED".equals(challenge.validationStatus())
                || challenge.validatedVersion() == null
                || challenge.validatedVersion() != challenge.currentVersion()) {
            throw new ConflictException("challenge_validation_required",
                    "solução e testes precisam passar no runner antes de publicar");
        }
        Challenge updated = challenge.published(Instant.now());
        store.updateChallenge(updated);
        outbox.publish(challenge.id(), "challenge", "education.challenge.published.v1",
                "{\"challengeId\":\"" + challenge.id() + "\",\"version\":"
                        + updated.currentVersion() + "}");
        return new ChallengeView(updated, version(challengeId, updated.currentVersion()));
    }

    public String hint(UUID actorId, UUID challengeId, int level) {
        Challenge challenge = store.findChallenge(challengeId)
                .orElseThrow(() -> new NotFoundException("desafio não encontrado"));
        boolean published = "PUBLISHED".equals(challenge.status());
        if (!published && !challenge.ownerId().equals(actorId)) {
            throw new NotFoundException("desafio não encontrado");
        }
        ChallengeVersion version = version(challengeId,
                published ? challenge.publishedVersion() : challenge.currentVersion());
        JsonNode hints = readJson(version.hintsJson());
        if (level < 1 || level > hints.size()) {
            throw new NotFoundException("dica não encontrada para este nível");
        }
        return hints.get(level - 1).asString();
    }

    public Submission submit(UUID actorId, UUID challengeId, String language, String code,
                             String idempotencyKey) {
        requireExecutionEnabled();
        ChallengeView view = getPublished(challengeId);
        String lang = language == null ? "JAVA" : language.strip().toUpperCase();
        if (!ChallengeContentParser.ALLOWED_LANGUAGES.contains(lang)) {
            throw new IllegalArgumentException("linguagem fora da allowlist: " + lang);
        }
        if (code == null || code.isBlank()
                || code.getBytes(StandardCharsets.UTF_8).length > view.version().maxCodeBytes()) {
            throw new IllegalArgumentException("código inválido ou acima do limite");
        }
        String hash = hash(challengeId + "|" + lang + "|" + code);
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = store.findSubmissionByIdempotency(actorId, idempotencyKey);
            if (existing.isPresent()) {
                if (!existing.get().requestHash().equals(hash)) {
                    throw new ConflictException("idempotency_conflict",
                            "chave de idempotência reutilizada com outra submissão");
                }
                return existing.get();
            }
        }
        if (store.countQueuedSubmissions(actorId) >= maxQueuedPerUser) {
            throw new UnavailableException("submission_queue_full",
                    "fila de submissões do usuário cheia");
        }
        Instant now = Instant.now();
        Submission submission = new Submission(UUID.randomUUID(), challengeId,
                view.challenge().publishedVersion(), actorId, lang, code, "QUEUED", null, null,
                null, null, null, null,
                idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey.strip(),
                hash, now, now);
        store.saveSubmission(submission);
        RunnerJob job = newRunnerJob("SUBMISSION", view.challenge(), submission.id());
        store.saveRunnerJob(job);
        outbox.publish(submission.id(), "challenge_submission",
                "education.submission.requested.v1",
                "{\"submissionId\":\"" + submission.id() + "\",\"jobRef\":\""
                        + job.jobRef() + "\"}");
        return submission;
    }

    public Submission getSubmission(UUID actorId, UUID submissionId) {
        return store.findSubmission(submissionId)
                .filter(s -> s.userId().equals(actorId))
                .orElseThrow(() -> new NotFoundException("submissão não encontrada"));
    }

    public List<Submission> listSubmissions(UUID actorId, int limit) {
        return store.listSubmissionsByUser(actorId, clamp(limit));
    }

    public ImportedDraft importAiDraft(UUID actorId, UUID generationJobId, String kind,
                                       JsonNode content, JsonNode answerKey) {
        var existing = store.findImportedDraftByGenerationJob(generationJobId);
        if (existing.isPresent()) {
            if (!existing.get().ownerId().equals(actorId)) {
                throw new ConflictException("idempotency_conflict",
                        "job de geração já importado por outro usuário");
            }
            return existing.get();
        }
        if (content == null || !content.isObject()) {
            throw new IllegalArgumentException("conteúdo do rascunho obrigatório");
        }
        UUID challengeId = null;
        if ("CHALLENGE".equals(kind)) {
            ChallengeView created = create(actorId, content, null, null, null);
            challengeId = created.challenge().id();
        } else {
            if (!authorization.isAllowed(actorId, "ai:generate", "GLOBAL", null)) {
                throw new ForbiddenException("sem permissão para importar rascunho de IA");
            }
            if (!Set.of("QUIZ", "LESSON_DRAFT", "FLASHCARDS", "SUMMARY", "STUDY_PLAN")
                    .contains(kind)) {
                throw new IllegalArgumentException("tipo de rascunho desconhecido: " + kind);
            }
        }
        ImportedDraft draft = new ImportedDraft(UUID.randomUUID(), actorId, generationJobId, kind,
                mapper.writeValueAsString(content),
                answerKey == null ? null : mapper.writeValueAsString(answerKey),
                "DRAFT", challengeId, Instant.now());
        store.saveImportedDraft(draft);
        outbox.publish(draft.id(), "ai_imported_draft", "education.ai_draft.imported.v1",
                "{\"draftId\":\"" + draft.id() + "\",\"kind\":\"" + kind + "\"}");
        return draft;
    }

    public List<ImportedDraft> listImportedDrafts(UUID actorId, int limit) {
        return store.listImportedDrafts(actorId, clamp(limit));
    }

    public RunnerPayload claimRunnerJob(UUID jobRef) {
        RunnerJob job = store.findRunnerJob(jobRef)
                .orElseThrow(() -> new NotFoundException("job do runner não encontrado"));
        if ("COMPLETED".equals(job.status())) {
            throw new ConflictException("runner_job_completed", "job já concluído");
        }
        if (job.expiresAt().isBefore(Instant.now())) {
            throw new ConflictException("runner_job_expired", "jobRef expirado");
        }
        RunnerJob claimed = job.claimed(Instant.now());
        store.updateRunnerJob(claimed);
        ChallengeVersion version = version(job.challengeId(), job.challengeVersion());
        if ("VALIDATION".equals(job.purpose())) {
            JsonNode solution = readJson(version.referenceSolutionJson());
            return new RunnerPayload(claimed, solution.get("language").asString(),
                    solution.get("code").asString(), version);
        }
        Submission submission = store.findSubmission(job.submissionId())
                .orElseThrow(() -> new NotFoundException("submissão não encontrada"));
        if ("QUEUED".equals(submission.status())) {
            store.updateSubmission(submission.running(Instant.now()));
        }
        return new RunnerPayload(claimed, submission.language(), submission.code(), version);
    }

    public RunnerJob recordRunnerResult(UUID jobRef, RunnerResult result) {
        RunnerJob job = store.findRunnerJob(jobRef)
                .orElseThrow(() -> new NotFoundException("job do runner não encontrado"));
        if (result.verdict() == null || !VERDICTS.contains(result.verdict())) {
            throw new IllegalArgumentException("veredito inválido");
        }
        String stdout = truncate(result.stdout());
        String stderr = truncate(result.stderr());
        String testResults = sanitizeTestResults(result.testResultsJson());
        String resultHash = hash(result.verdict() + "|" + stdout + "|" + stderr + "|"
                + result.runtimeMs() + "|" + result.memoryKb() + "|" + testResults);
        if ("COMPLETED".equals(job.status())) {
            if (resultHash.equals(job.resultHash())) {
                return job;
            }
            throw new ConflictException("runner_result_conflict",
                    "resultado diferente para job já concluído");
        }
        if (job.expiresAt().isBefore(Instant.now())) {
            throw new ConflictException("runner_job_expired", "jobRef expirado");
        }
        RunnerJob completed = job.completed(resultHash);
        store.updateRunnerJob(completed);
        if ("VALIDATION".equals(job.purpose())) {
            Challenge challenge = store.findChallenge(job.challengeId())
                    .orElseThrow(() -> new NotFoundException("desafio não encontrado"));
            boolean passed = "ACCEPTED".equals(result.verdict());
            store.updateChallenge(challenge.validation(passed ? "PASSED" : "FAILED",
                    passed ? job.challengeVersion() : null, Instant.now()));
            outbox.publish(challenge.id(), "challenge", "education.challenge.validated.v1",
                    "{\"challengeId\":\"" + challenge.id() + "\",\"passed\":" + passed + "}");
        } else {
            Submission submission = store.findSubmission(job.submissionId())
                    .orElseThrow(() -> new NotFoundException("submissão não encontrada"));
            store.updateSubmission(submission.completed(result.verdict(), stdout, stderr,
                    result.runtimeMs(), result.memoryKb(), testResults, Instant.now()));
            outbox.publish(submission.id(), "challenge_submission",
                    "education.submission.evaluated.v1",
                    "{\"submissionId\":\"" + submission.id() + "\",\"verdict\":\""
                            + result.verdict() + "\"}");
        }
        return completed;
    }

    private RunnerJob newRunnerJob(String purpose, Challenge challenge, UUID submissionId) {
        Instant now = Instant.now();
        int version = "SUBMISSION".equals(purpose)
                ? challenge.publishedVersion() : challenge.currentVersion();
        return new RunnerJob(UUID.randomUUID(), purpose, challenge.id(), version, submissionId,
                "QUEUED", null, now.plus(jobTtlMinutes, ChronoUnit.MINUTES), null, now);
    }

    private void requireExecutionEnabled() {
        if (!executionEnabled) {
            throw new UnavailableException(EXECUTION_DISABLED,
                    "execução de código desabilitada até o gate de segurança do runner (R04) "
                            + "passar em host isolado");
        }
    }

    private void requireManage(UUID actorId) {
        if (!authorization.isAllowed(actorId, "challenge:manage", "GLOBAL", null)) {
            throw new ForbiddenException("sem permissão para gerenciar desafios");
        }
    }

    private Challenge ownChallenge(UUID actorId, UUID challengeId) {
        return store.findChallenge(challengeId)
                .filter(c -> c.ownerId().equals(actorId))
                .orElseThrow(() -> new NotFoundException("desafio não encontrado"));
    }

    private ChallengeVersion version(UUID challengeId, Integer version) {
        if (version == null) {
            throw new NotFoundException("versão do desafio não encontrada");
        }
        return store.findVersion(challengeId, version)
                .orElseThrow(() -> new NotFoundException("versão do desafio não encontrada"));
    }

    private JsonNode readJson(String json) {
        return mapper.readTree(json);
    }

    private String sanitizeTestResults(String testResultsJson) {
        if (testResultsJson == null || testResultsJson.isBlank()) {
            return null;
        }
        JsonNode parsed = mapper.readTree(testResultsJson);
        if (!parsed.isArray() || parsed.size() > 200) {
            throw new IllegalArgumentException("testResults inválido");
        }
        ArrayNode sanitized = mapper.createArrayNode();
        parsed.forEach(item -> {
            if (!item.isObject() || item.get("name") == null || item.get("passed") == null) {
                throw new IllegalArgumentException("testResults inválido");
            }
            ObjectNode entry = sanitized.addObject();
            entry.put("name", item.get("name").asString());
            entry.put("passed", item.get("passed").asBoolean());
            entry.put("hidden", item.has("hidden") && item.get("hidden").asBoolean());
        });
        return mapper.writeValueAsString(sanitized);
    }

    private String truncate(String text) {
        if (text == null) {
            return null;
        }
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length <= STDOUT_LIMIT_BYTES) {
            return text;
        }
        return new String(bytes, 0, STDOUT_LIMIT_BYTES, StandardCharsets.UTF_8);
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("hash indisponível", e);
        }
    }

    private int clamp(int limit) {
        return Math.min(Math.max(limit, 1), 100);
    }
}

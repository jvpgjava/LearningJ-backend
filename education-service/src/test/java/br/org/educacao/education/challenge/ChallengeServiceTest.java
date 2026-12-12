package br.org.educacao.education.challenge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.education.challenge.application.port.out.ChallengeStore;
import br.org.educacao.education.challenge.application.usecase.ChallengeContentParser;
import br.org.educacao.education.challenge.application.usecase.ChallengeService;
import br.org.educacao.education.challenge.domain.model.Challenge;
import br.org.educacao.education.challenge.domain.model.ChallengeVersion;
import br.org.educacao.education.challenge.domain.model.ImportedDraft;
import br.org.educacao.education.challenge.domain.model.RunnerJob;
import br.org.educacao.education.challenge.domain.model.Submission;
import br.org.educacao.education.shared.application.port.out.AuthorizationPort;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import br.org.educacao.education.shared.domain.exception.UnavailableException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class ChallengeServiceTest {

    static class FakeChallengeStore implements ChallengeStore {
        final Map<UUID, Challenge> challenges = new HashMap<>();
        final Map<String, ChallengeVersion> versions = new HashMap<>();
        final Map<UUID, Submission> submissions = new HashMap<>();
        final Map<UUID, RunnerJob> jobs = new HashMap<>();
        final Map<UUID, ImportedDraft> drafts = new HashMap<>();

        public void saveChallenge(Challenge c) {
            challenges.put(c.id(), c);
        }

        public void updateChallenge(Challenge c) {
            challenges.put(c.id(), c);
        }

        public Optional<Challenge> findChallenge(UUID id) {
            return Optional.ofNullable(challenges.get(id));
        }

        public List<Challenge> listPublished(int limit) {
            return challenges.values().stream()
                    .filter(c -> "PUBLISHED".equals(c.status())).limit(limit).toList();
        }

        public List<Challenge> listByOwner(UUID ownerId, int limit) {
            return challenges.values().stream().filter(c -> c.ownerId().equals(ownerId))
                    .limit(limit).toList();
        }

        public void saveVersion(ChallengeVersion v) {
            versions.put(v.challengeId() + ":" + v.version(), v);
        }

        public Optional<ChallengeVersion> findVersion(UUID challengeId, int version) {
            return Optional.ofNullable(versions.get(challengeId + ":" + version));
        }

        public void saveSubmission(Submission s) {
            submissions.put(s.id(), s);
        }

        public void updateSubmission(Submission s) {
            submissions.put(s.id(), s);
        }

        public Optional<Submission> findSubmission(UUID id) {
            return Optional.ofNullable(submissions.get(id));
        }

        public Optional<Submission> findSubmissionByIdempotency(UUID userId, String key) {
            return submissions.values().stream()
                    .filter(s -> s.userId().equals(userId) && key.equals(s.idempotencyKey()))
                    .findFirst();
        }

        public List<Submission> listSubmissionsByUser(UUID userId, int limit) {
            return submissions.values().stream().filter(s -> s.userId().equals(userId))
                    .limit(limit).toList();
        }

        public long countQueuedSubmissions(UUID userId) {
            return submissions.values().stream()
                    .filter(s -> s.userId().equals(userId)
                            && ("QUEUED".equals(s.status()) || "RUNNING".equals(s.status())))
                    .count();
        }

        public void saveRunnerJob(RunnerJob job) {
            jobs.put(job.jobRef(), job);
        }

        public void updateRunnerJob(RunnerJob job) {
            jobs.put(job.jobRef(), job);
        }

        public Optional<RunnerJob> findRunnerJob(UUID jobRef) {
            return Optional.ofNullable(jobs.get(jobRef));
        }

        public void saveImportedDraft(ImportedDraft draft) {
            drafts.put(draft.id(), draft);
        }

        public Optional<ImportedDraft> findImportedDraftByGenerationJob(UUID generationJobId) {
            return drafts.values().stream()
                    .filter(d -> d.generationJobId().equals(generationJobId)).findFirst();
        }

        public List<ImportedDraft> listImportedDrafts(UUID ownerId, int limit) {
            return drafts.values().stream().filter(d -> d.ownerId().equals(ownerId))
                    .limit(limit).toList();
        }
    }

    static final String CONTENT = """
            {"title":"Soma dos pares","difficulty":"EASY","tags":["arrays"],
             "objectives":["laço único"],"statement":"Some os pares positivos.",
             "constraints":["n <= 100000"],"inputContract":"n e valores",
             "outputContract":"soma","examples":[{"input":"3\\n1 2 4","output":"6"}],
             "starterCode":{"JAVA":"public class Main {}"},
             "referenceSolution":{"language":"JAVA","code":"public class Main {}"},
             "publicTests":[{"name":"ex","input":"3\\n1 2 4","expectedOutput":"6"}],
             "hiddenTests":[{"name":"oculto","input":"2\\n-2 8","expectedOutput":"8"}],
             "expectedComplexity":"O(n)","hints":["um laço basta","resto por 2"],
             "rationale":"original"}
            """;

    private final UUID author = UUID.randomUUID();
    private final UUID reviewer = UUID.randomUUID();
    private final UUID student = UUID.randomUUID();
    private FakeChallengeStore store;
    private List<String> events;
    private ChallengeService disabled;
    private ChallengeService enabled;
    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        store = new FakeChallengeStore();
        events = new ArrayList<>();
        AuthorizationPort authorization = (userId, action, scope, scopeId) ->
                userId.equals(author) || userId.equals(reviewer);
        var outbox = new br.org.educacao.education.shared.application.port.out.OutboxPort() {
            public void publish(UUID aggregateId, String type, String eventType, String payload) {
                events.add(eventType);
            }
        };
        disabled = new ChallengeService(store, authorization, outbox,
                new ChallengeContentParser(), false, 10, 3);
        enabled = new ChallengeService(store, authorization, outbox,
                new ChallengeContentParser(), true, 10, 3);
    }

    private JsonNode content() {
        return mapper.readTree(CONTENT);
    }

    @Test
    void flagDesligadaBloqueiaValidacaoPublicacaoESubmissao() {
        ChallengeService.ChallengeView created = disabled.create(author, content(),
                null, null, null);
        UUID id = created.challenge().id();
        UnavailableException validation = assertThrows(UnavailableException.class,
                () -> disabled.requestValidation(author, id));
        assertEquals("challenge_execution_disabled", validation.code());
        assertThrows(UnavailableException.class, () -> disabled.publish(author, id));
        UnavailableException submission = assertThrows(UnavailableException.class,
                () -> disabled.submit(student, id, "JAVA", "class Main {}", null));
        assertEquals("challenge_execution_disabled", submission.code());
        assertTrue(store.submissions.isEmpty());
        assertTrue(store.jobs.isEmpty());
    }

    @Test
    void fluxoCompletoComFlagLigadaExigeRevisaoEValidacao() {
        ChallengeService.ChallengeView created = enabled.create(author, content(),
                2000, 256, 65536);
        UUID id = created.challenge().id();
        assertThrows(ConflictException.class, () -> enabled.publish(author, id));
        enabled.submitReview(author, id);
        assertThrows(ForbiddenException.class, () -> enabled.review(author, id, true));
        enabled.review(reviewer, id, true);
        ConflictException noValidation = assertThrows(ConflictException.class,
                () -> enabled.publish(author, id));
        assertEquals("challenge_validation_required", noValidation.code());

        RunnerJob validationJob = enabled.requestValidation(author, id);
        ChallengeService.RunnerPayload payload = enabled.claimRunnerJob(validationJob.jobRef());
        assertEquals("VALIDATION", payload.job().purpose());
        assertTrue(payload.code().contains("class Main"));
        enabled.recordRunnerResult(validationJob.jobRef(),
                new ChallengeService.RunnerResult("ACCEPTED", "6", "", 12L, 1024L,
                        "[{\"name\":\"ex\",\"passed\":true,\"hidden\":false},"
                                + "{\"name\":\"oculto\",\"passed\":true,\"hidden\":true}]"));
        ChallengeService.ChallengeView published = enabled.publish(author, id);
        assertEquals("PUBLISHED", published.challenge().status());
        assertEquals(1, enabled.listPublished(10).size());
        assertEquals("um laço basta", enabled.hint(student, id, 1));
        assertThrows(NotFoundException.class, () -> enabled.hint(student, id, 9));
        assertTrue(events.contains("education.challenge.published.v1"));
    }

    @Test
    void submissaoIdempotenteResultadoIdempotenteEBola() {
        UUID id = publishChallenge();
        Submission submission = enabled.submit(student, id, "JAVA", "class Main {}", "key-1");
        Submission replay = enabled.submit(student, id, "JAVA", "class Main {}", "key-1");
        assertEquals(submission.id(), replay.id());
        assertThrows(ConflictException.class,
                () -> enabled.submit(student, id, "JAVA", "class Outra {}", "key-1"));
        assertThrows(NotFoundException.class,
                () -> enabled.getSubmission(UUID.randomUUID(), submission.id()));

        RunnerJob job = store.jobs.values().stream()
                .filter(j -> "SUBMISSION".equals(j.purpose())).findFirst().orElseThrow();
        enabled.claimRunnerJob(job.jobRef());
        var result = new ChallengeService.RunnerResult("ACCEPTED", "6", "", 10L, 512L,
                "[{\"name\":\"ex\",\"passed\":true,\"hidden\":false},"
                        + "{\"name\":\"oculto\",\"passed\":true,\"hidden\":true,"
                        + "\"expectedOutput\":\"8\"}]");
        enabled.recordRunnerResult(job.jobRef(), result);
        enabled.recordRunnerResult(job.jobRef(), result);
        Submission done = enabled.getSubmission(student, submission.id());
        assertEquals("COMPLETED", done.status());
        assertEquals("ACCEPTED", done.verdict());
        assertFalse(done.testResultsJson().contains("expectedOutput"));
        assertThrows(ConflictException.class, () -> enabled.recordRunnerResult(job.jobRef(),
                new ChallengeService.RunnerResult("WRONG_ANSWER", "0", "", 10L, 512L, null)));
        assertThrows(ConflictException.class, () -> enabled.claimRunnerJob(job.jobRef()));
    }

    @Test
    void versaoImutavelImportacaoIaEPermissoes() {
        ChallengeService.ChallengeView created = disabled.create(author, content(),
                null, null, null);
        UUID id = created.challenge().id();
        ChallengeService.ChallengeView updated = disabled.update(author, id, content(),
                null, null, null);
        assertEquals(2, updated.challenge().currentVersion());
        assertTrue(store.findVersion(id, 1).isPresent());
        assertThrows(ForbiddenException.class,
                () -> disabled.create(student, content(), null, null, null));
        assertThrows(NotFoundException.class, () -> disabled.getPublished(id));
        assertThrows(IllegalArgumentException.class, () -> disabled.create(author,
                mapper.readTree(CONTENT.replace("\"JAVA\":\"public", "\"PYTHON\":\"print")),
                null, null, null));

        UUID generationJob = UUID.randomUUID();
        ImportedDraft draft = disabled.importAiDraft(author, generationJob, "CHALLENGE",
                content(), null);
        assertEquals("DRAFT", draft.status());
        assertTrue(draft.challengeId() != null);
        assertEquals(draft.id(),
                disabled.importAiDraft(author, generationJob, "CHALLENGE", content(), null).id());
        ImportedDraft quiz = disabled.importAiDraft(author, UUID.randomUUID(), "QUIZ",
                mapper.readTree("{\"title\":\"Q\",\"questions\":[]}"),
                mapper.readTree("[{\"correctIndex\":0}]"));
        assertEquals("QUIZ", quiz.kind());
        assertEquals(2, disabled.listImportedDrafts(author, 10).size());
        assertThrows(ForbiddenException.class, () -> disabled.importAiDraft(student,
                UUID.randomUUID(), "SUMMARY", mapper.readTree("{\"title\":\"S\"}"), null));
    }

    private UUID publishChallenge() {
        ChallengeService.ChallengeView created = enabled.create(author, content(),
                null, null, null);
        UUID id = created.challenge().id();
        enabled.submitReview(author, id);
        enabled.review(reviewer, id, true);
        RunnerJob job = enabled.requestValidation(author, id);
        enabled.claimRunnerJob(job.jobRef());
        enabled.recordRunnerResult(job.jobRef(), new ChallengeService.RunnerResult(
                "ACCEPTED", "", "", 1L, 1L, null));
        enabled.publish(author, id);
        return id;
    }
}

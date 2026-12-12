package br.org.educacao.education.challenge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.education.challenge.application.usecase.ChallengeContentParser;
import br.org.educacao.education.challenge.application.usecase.ChallengeService;
import br.org.educacao.education.challenge.domain.model.RunnerJob;
import br.org.educacao.education.shared.application.port.out.AuthorizationPort;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import br.org.educacao.education.shared.domain.exception.UnavailableException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class ChallengeExtraTest {

    private final UUID author = UUID.randomUUID();
    private final UUID reviewer = UUID.randomUUID();
    private final UUID student = UUID.randomUUID();
    private ChallengeServiceTest.FakeChallengeStore store;
    private ChallengeService enabled;
    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        store = new ChallengeServiceTest.FakeChallengeStore();
        AuthorizationPort authorization = (userId, action, scope, scopeId) ->
                userId.equals(author) || userId.equals(reviewer);
        enabled = new ChallengeService(store, authorization,
                (aggregateId, type, eventType, payload) -> {
                }, new ChallengeContentParser(), true, 10, 1);
    }

    private JsonNode content() {
        return mapper.readTree(ChallengeServiceTest.CONTENT);
    }

    private UUID published() {
        UUID id = enabled.create(author, content(), null, null, null).challenge().id();
        enabled.submitReview(author, id);
        enabled.review(reviewer, id, true);
        RunnerJob job = enabled.requestValidation(author, id);
        enabled.claimRunnerJob(job.jobRef());
        enabled.recordRunnerResult(job.jobRef(), new ChallengeService.RunnerResult(
                "ACCEPTED", "", "", 1L, 1L, null));
        enabled.publish(author, id);
        return id;
    }

    @Test
    void parserRejeitaConteudosInvalidos() {
        ChallengeContentParser parser = new ChallengeContentParser();
        UUID id = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,
                () -> parser.parse(id, 1, author, null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> parser.parse(id, 1, author,
                mapper.readTree("{\"title\":\"x\"}"), null, null, null));
        assertThrows(IllegalArgumentException.class, () -> parser.parse(id, 1, author,
                content(), 50, null, null));
        assertThrows(IllegalArgumentException.class, () -> parser.parse(id, 1, author,
                content(), null, 8, null));
        assertThrows(IllegalArgumentException.class, () -> parser.parse(id, 1, author,
                mapper.readTree(ChallengeServiceTest.CONTENT.replace(
                        "\"difficulty\":\"EASY\"", "\"difficulty\":\"EXTREME\"")),
                null, null, null));
        assertThrows(IllegalArgumentException.class, () -> parser.parse(id, 1, author,
                mapper.readTree(ChallengeServiceTest.CONTENT.replace(
                        "\"hiddenTests\"", "\"hidden\"")), null, null, null));
    }

    @Test
    void filaCheiaLinguagemECodigoInvalidos() {
        UUID id = published();
        enabled.submit(student, id, "JAVA", "class Main {}", null);
        UnavailableException full = assertThrows(UnavailableException.class,
                () -> enabled.submit(student, id, "JAVA", "class Main {}", null));
        assertEquals("submission_queue_full", full.code());
        assertThrows(IllegalArgumentException.class,
                () -> enabled.submit(UUID.randomUUID(), id, "PYTHON", "print(1)", null));
        assertThrows(IllegalArgumentException.class,
                () -> enabled.submit(UUID.randomUUID(), id, "JAVA", " ", null));
        assertThrows(NotFoundException.class,
                () -> enabled.submit(student, UUID.randomUUID(), "JAVA", "class Main {}", null));
    }

    @Test
    void jobExpiradoVereditoInvalidoEStdoutTruncado() {
        UUID id = published();
        var submission = enabled.submit(student, id, "JAVA", "class Main {}", null);
        RunnerJob job = store.jobs.values().stream()
                .filter(j -> "SUBMISSION".equals(j.purpose())).findFirst().orElseThrow();
        assertThrows(IllegalArgumentException.class, () -> enabled.recordRunnerResult(
                job.jobRef(), new ChallengeService.RunnerResult("PASSOU", "", "", 1L, 1L, null)));
        assertThrows(IllegalArgumentException.class, () -> enabled.recordRunnerResult(
                job.jobRef(), new ChallengeService.RunnerResult("ACCEPTED", "", "", 1L, 1L,
                        "{\"nao\":\"array\"}")));
        String huge = "x".repeat(100000);
        enabled.recordRunnerResult(job.jobRef(), new ChallengeService.RunnerResult(
                "WRONG_ANSWER", huge, huge, 5L, 5L, "[]"));
        var done = enabled.getSubmission(student, submission.id());
        assertTrue(done.stdout().length() <= 65536);
        assertTrue(done.stderr().length() <= 65536);

        RunnerJob expired = new RunnerJob(UUID.randomUUID(), "VALIDATION", id, 1, null,
                "QUEUED", null, Instant.now().minusSeconds(60), null, Instant.now());
        store.saveRunnerJob(expired);
        ConflictException error = assertThrows(ConflictException.class,
                () -> enabled.claimRunnerJob(expired.jobRef()));
        assertEquals("runner_job_expired", error.code());
        assertThrows(NotFoundException.class,
                () -> enabled.claimRunnerJob(UUID.randomUUID()));
    }

    @Test
    void validacaoFalhaRejeicaoEEdicaoVoltaParaRascunho() {
        UUID id = enabled.create(author, content(), null, null, null).challenge().id();
        assertEquals("dica um".length() > 0, enabled.hint(author, id, 1).length() > 0);
        assertThrows(NotFoundException.class, () -> enabled.hint(student, id, 1));
        enabled.submitReview(author, id);
        assertEquals("REJECTED", enabled.review(reviewer, id, false).challenge().status());
        assertEquals("DRAFT", enabled.update(author, id, content(), null, null, null)
                .challenge().status());
        enabled.submitReview(author, id);
        enabled.review(reviewer, id, true);
        RunnerJob job = enabled.requestValidation(author, id);
        enabled.claimRunnerJob(job.jobRef());
        enabled.recordRunnerResult(job.jobRef(), new ChallengeService.RunnerResult(
                "WRONG_ANSWER", "", "", 1L, 1L, null));
        assertEquals("FAILED",
                enabled.getForManage(author, id).challenge().validationStatus());
        assertThrows(ConflictException.class, () -> enabled.publish(author, id));
        assertEquals(1, enabled.listMine(author, 10).size());
        assertThrows(NotFoundException.class,
                () -> enabled.getForManage(reviewer, id));
    }

    @Test
    void importacaoConflitoETipoDesconhecido() {
        UUID generationJob = UUID.randomUUID();
        enabled.importAiDraft(author, generationJob, "SUMMARY",
                mapper.readTree("{\"title\":\"S\"}"), null);
        assertThrows(ConflictException.class, () -> enabled.importAiDraft(reviewer,
                generationJob, "SUMMARY", mapper.readTree("{\"title\":\"S\"}"), null));
        assertThrows(IllegalArgumentException.class, () -> enabled.importAiDraft(author,
                UUID.randomUUID(), "VIDEO", mapper.readTree("{\"title\":\"V\"}"), null));
        assertThrows(IllegalArgumentException.class, () -> enabled.importAiDraft(author,
                UUID.randomUUID(), "SUMMARY", null, null));
    }
}

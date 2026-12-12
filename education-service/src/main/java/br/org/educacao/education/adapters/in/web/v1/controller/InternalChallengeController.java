package br.org.educacao.education.adapters.in.web.v1.controller;

import br.org.educacao.education.challenge.application.usecase.ChallengeService;
import br.org.educacao.education.challenge.domain.model.ImportedDraft;
import br.org.educacao.education.challenge.domain.model.RunnerJob;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Rotas internas (X-Service-Token, nunca roteadas pelo gateway):
 * importação de rascunho do ai-service e contrato do code-runner
 * (jobRef com TTL curto; payload retirado aqui, resultado idempotente).
 */
@RestController
public class InternalChallengeController {

    public record ImportAiDraftRequest(@NotNull UUID actorId, @NotNull UUID generationJobId,
                                       @NotNull @Size(max = 32) String kind,
                                       @NotNull JsonNode content, JsonNode answerKey) {
    }

    public record ImportAiDraftResponse(UUID importedId, UUID draftId, String kind,
                                        String status, UUID challengeId) {
    }

    public record RunnerResultRequest(@NotNull @Size(max = 32) String verdict,
                                      @Size(max = 200000) String stdout,
                                      @Size(max = 200000) String stderr,
                                      Long runtimeMs, Long memoryKb, JsonNode testResults) {
    }

    public record RunnerJobResponse(UUID jobRef, String purpose, String status,
                                    Instant expiresAt) {
    }

    private final ChallengeService challenges;
    private final ObjectMapper mapper = new ObjectMapper();

    public InternalChallengeController(ChallengeService challenges) {
        this.challenges = challenges;
    }

    @PostMapping("/internal/v1/ai-drafts/import")
    public ImportAiDraftResponse importAiDraft(@Valid @RequestBody ImportAiDraftRequest request) {
        ImportedDraft draft = challenges.importAiDraft(request.actorId(),
                request.generationJobId(), request.kind(), request.content(), request.answerKey());
        UUID importedId = draft.challengeId() != null ? draft.challengeId() : draft.id();
        return new ImportAiDraftResponse(importedId, draft.id(), draft.kind(), draft.status(),
                draft.challengeId());
    }

    @PostMapping("/internal/v1/runner/jobs/{jobRef}/payload")
    public JsonNode runnerPayload(@PathVariable UUID jobRef) {
        ChallengeService.RunnerPayload payload = challenges.claimRunnerJob(jobRef);
        ObjectNode body = mapper.createObjectNode();
        body.put("jobRef", payload.job().jobRef().toString());
        body.put("purpose", payload.job().purpose());
        body.put("challengeId", payload.job().challengeId().toString());
        body.put("challengeVersion", payload.job().challengeVersion());
        if (payload.job().submissionId() != null) {
            body.put("submissionId", payload.job().submissionId().toString());
        }
        body.put("language", payload.language());
        body.put("code", payload.code());
        body.put("expiresAt", payload.job().expiresAt().toString());
        ObjectNode limits = body.putObject("limits");
        limits.put("timeLimitMs", payload.version().timeLimitMs());
        limits.put("memoryLimitMb", payload.version().memoryLimitMb());
        limits.put("maxCodeBytes", payload.version().maxCodeBytes());
        limits.put("stdoutLimitBytes", 65536);
        ArrayNode tests = body.putArray("tests");
        addTests(tests, payload.version().publicTestsJson(), false);
        addTests(tests, payload.version().hiddenTestsJson(), true);
        return body;
    }

    @PostMapping("/internal/v1/runner/jobs/{jobRef}/result")
    public RunnerJobResponse runnerResult(@PathVariable UUID jobRef,
                                          @Valid @RequestBody RunnerResultRequest request) {
        RunnerJob job = challenges.recordRunnerResult(jobRef,
                new ChallengeService.RunnerResult(request.verdict(), request.stdout(),
                        request.stderr(), request.runtimeMs(), request.memoryKb(),
                        request.testResults() == null ? null
                                : mapper.writeValueAsString(request.testResults())));
        return new RunnerJobResponse(job.jobRef(), job.purpose(), job.status(), job.expiresAt());
    }

    private void addTests(ArrayNode tests, String testsJson, boolean hidden) {
        for (JsonNode test : mapper.readTree(testsJson)) {
            ObjectNode entry = tests.addObject();
            entry.put("name", test.get("name").asString());
            entry.put("input", test.get("input").asString());
            entry.put("expectedOutput", test.get("expectedOutput").asString());
            entry.put("hidden", hidden);
        }
    }
}

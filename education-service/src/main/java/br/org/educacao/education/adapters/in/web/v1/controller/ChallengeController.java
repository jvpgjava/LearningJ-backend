package br.org.educacao.education.adapters.in.web.v1.controller;

import br.org.educacao.education.adapters.in.web.v1.ActorResolver;
import br.org.educacao.education.challenge.application.usecase.ChallengeService;
import br.org.educacao.education.challenge.domain.model.ChallengeVersion;
import br.org.educacao.education.challenge.domain.model.ImportedDraft;
import br.org.educacao.education.challenge.domain.model.RunnerJob;
import br.org.educacao.education.challenge.domain.model.Submission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Desafios (E09). DTO público nunca contém testes ocultos nem solução
 * de referência; DTO de gestão é só do dono/revisor autorizado.
 * Publicação/submissão respondem 503 {@code challenge_execution_disabled}
 * enquanto o gate R04 do runner não passar.
 */
@RestController
public class ChallengeController {

    public record ChallengeContentRequest(@NotNull JsonNode content,
                                          @Min(100) @Max(10000) Integer timeLimitMs,
                                          @Min(16) @Max(1024) Integer memoryLimitMb,
                                          @Min(1024) @Max(262144) Integer maxCodeBytes) {
    }

    public record ReviewRequest(@NotNull Boolean approve, @Size(max = 1000) String note) {
    }

    public record SubmitRequest(@Size(max = 16) String language,
                                @NotBlank @Size(max = 262144) String code) {
    }

    public record PublicChallengeResponse(UUID id, String status, int version, String title,
                                          String difficulty, JsonNode tags, JsonNode objectives,
                                          String statement, JsonNode constraints,
                                          String inputContract, String outputContract,
                                          JsonNode examples, JsonNode starterCode,
                                          JsonNode publicTests, String expectedComplexity,
                                          int hintsCount, int timeLimitMs, int memoryLimitMb,
                                          int maxCodeBytes, boolean executionEnabled) {
    }

    public record ManageChallengeResponse(UUID id, UUID ownerId, String status, int version,
                                          Integer publishedVersion, String validationStatus,
                                          Integer validatedVersion, JsonNode content,
                                          int timeLimitMs, int memoryLimitMb, int maxCodeBytes,
                                          boolean executionEnabled, Instant createdAt,
                                          Instant updatedAt) {
    }

    public record HintResponse(UUID challengeId, int level, String hint) {
    }

    public record ValidationResponse(UUID challengeId, UUID jobRef, String status,
                                     Instant expiresAt) {
    }

    public record SubmissionResponse(UUID id, UUID challengeId, int challengeVersion,
                                     String language, String code, String status, String verdict,
                                     String stdout, String stderr, Long runtimeMs, Long memoryKb,
                                     JsonNode publicTestResults, int hiddenTestsPassed,
                                     int hiddenTestsTotal, Instant createdAt, Instant updatedAt) {
    }

    public record ImportedDraftResponse(UUID id, String kind, String status, UUID challengeId,
                                        JsonNode content, JsonNode answerKey, Instant createdAt) {
    }

    private final ChallengeService challenges;
    private final ObjectMapper mapper = new ObjectMapper();

    public ChallengeController(ChallengeService challenges) {
        this.challenges = challenges;
    }

    @GetMapping("/api/v1/challenges")
    public List<PublicChallengeResponse> listPublished(
            @RequestParam(defaultValue = "20") int limit) {
        return challenges.listPublished(limit).stream().map(this::publicView).toList();
    }

    @GetMapping("/api/v1/challenges/{challengeId}")
    public PublicChallengeResponse getPublished(@PathVariable UUID challengeId) {
        return publicView(challenges.getPublished(challengeId));
    }

    @GetMapping("/api/v1/challenges/{challengeId}/hints/{level}")
    public HintResponse hint(Authentication authentication, @PathVariable UUID challengeId,
                             @PathVariable int level) {
        String hint = challenges.hint(ActorResolver.currentUserId(authentication), challengeId,
                level);
        return new HintResponse(challengeId, level, hint);
    }

    @PostMapping("/api/v1/creator/challenges")
    public ResponseEntity<ManageChallengeResponse> create(
            Authentication authentication, @Valid @RequestBody ChallengeContentRequest request) {
        ManageChallengeResponse response = manageView(challenges.create(
                ActorResolver.currentUserId(authentication), request.content(),
                request.timeLimitMs(), request.memoryLimitMb(), request.maxCodeBytes()));
        return ResponseEntity.created(URI.create("/api/v1/creator/challenges/" + response.id()))
                .body(response);
    }

    @GetMapping("/api/v1/creator/challenges")
    public List<ManageChallengeResponse> listMine(Authentication authentication,
                                                  @RequestParam(defaultValue = "20") int limit) {
        return challenges.listMine(ActorResolver.currentUserId(authentication), limit)
                .stream().map(this::manageView).toList();
    }

    @GetMapping("/api/v1/creator/challenges/{challengeId}")
    public ManageChallengeResponse getForManage(Authentication authentication,
                                                @PathVariable UUID challengeId) {
        return manageView(challenges.getForManage(
                ActorResolver.currentUserId(authentication), challengeId));
    }

    @PutMapping("/api/v1/creator/challenges/{challengeId}")
    public ManageChallengeResponse update(Authentication authentication,
                                          @PathVariable UUID challengeId,
                                          @Valid @RequestBody ChallengeContentRequest request) {
        return manageView(challenges.update(ActorResolver.currentUserId(authentication),
                challengeId, request.content(), request.timeLimitMs(), request.memoryLimitMb(),
                request.maxCodeBytes()));
    }

    @PostMapping("/api/v1/creator/challenges/{challengeId}/submit-review")
    public ManageChallengeResponse submitReview(Authentication authentication,
                                                @PathVariable UUID challengeId) {
        return manageView(challenges.submitReview(
                ActorResolver.currentUserId(authentication), challengeId));
    }

    @PostMapping("/api/v1/creator/challenges/{challengeId}/review")
    public ManageChallengeResponse review(Authentication authentication,
                                          @PathVariable UUID challengeId,
                                          @Valid @RequestBody ReviewRequest request) {
        return manageView(challenges.review(ActorResolver.currentUserId(authentication),
                challengeId, request.approve()));
    }

    @PostMapping("/api/v1/creator/challenges/{challengeId}/validate")
    public ResponseEntity<ValidationResponse> validate(Authentication authentication,
                                                       @PathVariable UUID challengeId) {
        RunnerJob job = challenges.requestValidation(
                ActorResolver.currentUserId(authentication), challengeId);
        return ResponseEntity.accepted().body(new ValidationResponse(challengeId, job.jobRef(),
                job.status(), job.expiresAt()));
    }

    @PostMapping("/api/v1/creator/challenges/{challengeId}/publish")
    public ManageChallengeResponse publish(Authentication authentication,
                                           @PathVariable UUID challengeId) {
        return manageView(challenges.publish(
                ActorResolver.currentUserId(authentication), challengeId));
    }

    @PostMapping("/api/v1/challenges/{challengeId}/submissions")
    public ResponseEntity<SubmissionResponse> submit(
            Authentication authentication, @PathVariable UUID challengeId,
            @Valid @RequestBody SubmitRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        Submission submission = challenges.submit(ActorResolver.currentUserId(authentication),
                challengeId, request.language(), request.code(), idempotencyKey);
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/submissions/" + submission.id()))
                .body(submissionView(submission));
    }

    @GetMapping("/api/v1/submissions")
    public List<SubmissionResponse> listSubmissions(Authentication authentication,
                                                    @RequestParam(defaultValue = "20") int limit) {
        return challenges.listSubmissions(ActorResolver.currentUserId(authentication), limit)
                .stream().map(this::submissionView).toList();
    }

    @GetMapping("/api/v1/submissions/{submissionId}")
    public SubmissionResponse getSubmission(Authentication authentication,
                                            @PathVariable UUID submissionId) {
        return submissionView(challenges.getSubmission(
                ActorResolver.currentUserId(authentication), submissionId));
    }

    @GetMapping("/api/v1/creator/ai-drafts")
    public List<ImportedDraftResponse> listAiDrafts(Authentication authentication,
                                                    @RequestParam(defaultValue = "20") int limit) {
        return challenges.listImportedDrafts(ActorResolver.currentUserId(authentication), limit)
                .stream().map(this::draftView).toList();
    }

    private PublicChallengeResponse publicView(ChallengeService.ChallengeView view) {
        ChallengeVersion v = view.version();
        return new PublicChallengeResponse(view.challenge().id(), view.challenge().status(),
                v.version(), v.title(), v.difficulty(), parse(v.tagsJson()),
                parse(v.objectivesJson()), v.statement(), parse(v.constraintsJson()),
                v.inputContract(), v.outputContract(), parse(v.examplesJson()),
                parse(v.starterCodeJson()), parse(v.publicTestsJson()), v.expectedComplexity(),
                parse(v.hintsJson()).size(), v.timeLimitMs(), v.memoryLimitMb(), v.maxCodeBytes(),
                challenges.executionEnabled());
    }

    private ManageChallengeResponse manageView(ChallengeService.ChallengeView view) {
        ChallengeVersion v = view.version();
        ObjectNode content = mapper.createObjectNode();
        content.put("title", v.title());
        content.put("difficulty", v.difficulty());
        content.set("tags", parse(v.tagsJson()));
        content.set("objectives", parse(v.objectivesJson()));
        content.put("statement", v.statement());
        content.set("constraints", parse(v.constraintsJson()));
        content.put("inputContract", v.inputContract());
        content.put("outputContract", v.outputContract());
        content.set("examples", parse(v.examplesJson()));
        content.set("starterCode", parse(v.starterCodeJson()));
        content.set("referenceSolution", parse(v.referenceSolutionJson()));
        content.set("publicTests", parse(v.publicTestsJson()));
        content.set("hiddenTests", parse(v.hiddenTestsJson()));
        content.put("expectedComplexity", v.expectedComplexity());
        content.set("hints", parse(v.hintsJson()));
        content.put("rationale", v.rationale());
        return new ManageChallengeResponse(view.challenge().id(), view.challenge().ownerId(),
                view.challenge().status(), v.version(), view.challenge().publishedVersion(),
                view.challenge().validationStatus(), view.challenge().validatedVersion(), content,
                v.timeLimitMs(), v.memoryLimitMb(), v.maxCodeBytes(),
                challenges.executionEnabled(), view.challenge().createdAt(),
                view.challenge().updatedAt());
    }

    private SubmissionResponse submissionView(Submission s) {
        ArrayNode publicResults = mapper.createArrayNode();
        int hiddenPassed = 0;
        int hiddenTotal = 0;
        if (s.testResultsJson() != null) {
            for (JsonNode item : parse(s.testResultsJson())) {
                if (item.has("hidden") && item.get("hidden").asBoolean()) {
                    hiddenTotal++;
                    if (item.get("passed").asBoolean()) {
                        hiddenPassed++;
                    }
                } else {
                    publicResults.add(item);
                }
            }
        }
        return new SubmissionResponse(s.id(), s.challengeId(), s.challengeVersion(), s.language(),
                s.code(), s.status(), s.verdict(), s.stdout(), s.stderr(), s.runtimeMs(),
                s.memoryKb(), publicResults, hiddenPassed, hiddenTotal, s.createdAt(),
                s.updatedAt());
    }

    private ImportedDraftResponse draftView(ImportedDraft draft) {
        return new ImportedDraftResponse(draft.id(), draft.kind(), draft.status(),
                draft.challengeId(), parse(draft.contentJson()), parse(draft.answerKeyJson()),
                draft.createdAt());
    }

    private JsonNode parse(String json) {
        return json == null ? null : mapper.readTree(json);
    }
}

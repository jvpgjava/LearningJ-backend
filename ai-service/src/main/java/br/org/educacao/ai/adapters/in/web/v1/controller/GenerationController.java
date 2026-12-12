package br.org.educacao.ai.adapters.in.web.v1.controller;

import br.org.educacao.ai.adapters.in.web.v1.ActorResolver;
import br.org.educacao.ai.generation.application.usecase.CodeArenaService;
import br.org.educacao.ai.generation.application.usecase.GenerationService;
import br.org.educacao.ai.generation.domain.model.GenerationJob;
import br.org.educacao.ai.generation.domain.model.GenerationKind;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Geração estruturada (A05/A06): job assíncrono 202, revisão humana e
 * importação como rascunho no Education. Gabarito só no detalhe do
 * dono; listagem nunca traz conteúdo nem gabarito.
 */
@RestController
@RequestMapping("/api/v1/ai")
public class GenerationController {

    public record CreateGenerationRequest(@NotNull GenerationKind kind,
                                          @NotBlank @Size(max = 500) String topic,
                                          @Size(max = 16) String difficulty,
                                          @Size(max = 16) String language) {
    }

    public record ReviewRequest(@NotNull Boolean approve, @Size(max = 1000) String note) {
    }

    public record HintRequest(@NotBlank @Size(max = 5000) String statement,
                              @Min(1) @Max(3) int level,
                              @Size(max = 20000) String studentCode) {
    }

    public record CodeReviewRequest(@Size(max = 16) String language,
                                    @NotBlank @Size(max = 50000) String code,
                                    @Size(max = 2000) String statement) {
    }

    public record GenerationJobResponse(UUID id, String kind, String status, String topic,
                                        String difficulty, String language, String promptVersion,
                                        String provider, String model, boolean fallback,
                                        JsonNode content, JsonNode answerKey, String errorCode,
                                        UUID importedId, Instant createdAt, Instant updatedAt) {
    }

    public record ArenaResponse(String provider, String model, boolean fallback,
                                JsonNode content) {
    }

    private final GenerationService generations;
    private final CodeArenaService arena;
    private final ObjectMapper mapper = new ObjectMapper();

    public GenerationController(GenerationService generations, CodeArenaService arena) {
        this.generations = generations;
        this.arena = arena;
    }

    @PostMapping("/generations")
    public ResponseEntity<GenerationJobResponse> create(
            Authentication authentication,
            @Valid @RequestBody CreateGenerationRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        GenerationJob job = generations.create(ActorResolver.currentUserId(authentication),
                new GenerationService.CreateCommand(request.kind(), request.topic(),
                        request.difficulty(), request.language(), idempotencyKey));
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/ai/generations/" + job.id()))
                .body(summary(job));
    }

    @GetMapping("/generations")
    public List<GenerationJobResponse> list(Authentication authentication,
                                            @RequestParam(defaultValue = "20") int limit) {
        return generations.list(ActorResolver.currentUserId(authentication), limit)
                .stream().map(this::summary).toList();
    }

    @GetMapping("/generations/{jobId}")
    public GenerationJobResponse get(Authentication authentication, @PathVariable UUID jobId) {
        return detail(generations.get(ActorResolver.currentUserId(authentication), jobId));
    }

    @PostMapping("/generations/{jobId}/cancel")
    public GenerationJobResponse cancel(Authentication authentication,
                                        @PathVariable UUID jobId) {
        return summary(generations.cancel(ActorResolver.currentUserId(authentication), jobId));
    }

    @PostMapping("/generations/{jobId}/review")
    public GenerationJobResponse review(Authentication authentication, @PathVariable UUID jobId,
                                        @Valid @RequestBody ReviewRequest request) {
        return detail(generations.review(ActorResolver.currentUserId(authentication), jobId,
                request.approve()));
    }

    @PostMapping("/generations/{jobId}/import")
    public GenerationJobResponse importDraft(Authentication authentication,
                                             @PathVariable UUID jobId) {
        return detail(generations.importDraft(ActorResolver.currentUserId(authentication), jobId));
    }

    @PostMapping("/code-arena/hints")
    public ArenaResponse hint(Authentication authentication,
                              @Valid @RequestBody HintRequest request) {
        CodeArenaService.ArenaResult result = arena.hint(
                ActorResolver.currentUserId(authentication), request.statement(),
                request.level(), request.studentCode());
        return new ArenaResponse(result.provider(), result.model(), result.fallback(),
                parse(result.contentJson()));
    }

    @PostMapping("/code-arena/reviews")
    public ArenaResponse reviewCode(Authentication authentication,
                                    @Valid @RequestBody CodeReviewRequest request) {
        CodeArenaService.ArenaResult result = arena.review(
                ActorResolver.currentUserId(authentication), request.language(), request.code(),
                request.statement());
        return new ArenaResponse(result.provider(), result.model(), result.fallback(),
                parse(result.contentJson()));
    }

    private GenerationJobResponse summary(GenerationJob job) {
        return new GenerationJobResponse(job.id(), job.kind().name(), job.status().name(),
                job.topic(), job.difficulty(), job.language(), job.promptVersion(),
                job.provider(), job.model(), job.fallback(), null, null, job.errorCode(),
                job.importedId(), job.createdAt(), job.updatedAt());
    }

    private GenerationJobResponse detail(GenerationJob job) {
        return new GenerationJobResponse(job.id(), job.kind().name(), job.status().name(),
                job.topic(), job.difficulty(), job.language(), job.promptVersion(),
                job.provider(), job.model(), job.fallback(), parse(job.outputJson()),
                parse(job.answerKeyJson()), job.errorCode(), job.importedId(), job.createdAt(),
                job.updatedAt());
    }

    private JsonNode parse(String json) {
        return json == null ? null : mapper.readTree(json);
    }
}

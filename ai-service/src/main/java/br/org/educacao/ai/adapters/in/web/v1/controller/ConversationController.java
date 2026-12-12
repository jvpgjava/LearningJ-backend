package br.org.educacao.ai.adapters.in.web.v1.controller;

import br.org.educacao.ai.adapters.in.web.v1.ActorResolver;
import br.org.educacao.ai.adapters.in.web.v1.dto.request.AiRequests;
import br.org.educacao.ai.adapters.in.web.v1.dto.response.AiResponses;
import br.org.educacao.ai.tutor.application.port.in.TutorUseCase;
import jakarta.validation.Valid;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/ai")
public class ConversationController {

    private static final Logger log = LoggerFactory.getLogger(ConversationController.class);
    static final long SSE_TIMEOUT_MS = 120_000;

    private final TutorUseCase tutor;
    private final Executor executor;

    public ConversationController(TutorUseCase tutor,
                                  @Qualifier("aiStreamExecutor") Executor executor) {
        this.tutor = tutor;
        this.executor = executor;
    }

    @PostMapping("/conversations")
    public ResponseEntity<AiResponses.ConversationResponse> create(
            Authentication authentication,
            @Valid @RequestBody AiRequests.CreateConversationRequest request) {
        AiResponses.ConversationResponse response = AiResponses.ConversationResponse.from(
                tutor.createConversation(ActorResolver.currentUserId(authentication),
                        request.courseId(), request.lessonId(), request.title()));
        return ResponseEntity.created(URI.create("/api/v1/ai/conversations/" + response.id()))
                .body(response);
    }

    @GetMapping("/conversations")
    public List<AiResponses.ConversationResponse> list(
            Authentication authentication,
            @RequestParam(defaultValue = "20") int limit) {
        return tutor.listConversations(ActorResolver.currentUserId(authentication), limit)
                .stream().map(AiResponses.ConversationResponse::from).toList();
    }

    @GetMapping("/conversations/{conversationId}")
    public AiResponses.ConversationResponse get(Authentication authentication,
                                                @PathVariable UUID conversationId) {
        return AiResponses.ConversationResponse.from(tutor.getConversation(
                ActorResolver.currentUserId(authentication), conversationId));
    }

    @DeleteMapping("/conversations/{conversationId}")
    public ResponseEntity<Void> delete(Authentication authentication,
                                       @PathVariable UUID conversationId) {
        tutor.deleteConversation(ActorResolver.currentUserId(authentication), conversationId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/conversations/{conversationId}/messages")
    public AiResponses.HistoryResponse history(
            Authentication authentication, @PathVariable UUID conversationId,
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(required = false) String cursor) {
        return AiResponses.HistoryResponse.from(tutor.history(
                ActorResolver.currentUserId(authentication), conversationId, limit, cursor));
    }

    /**
     * Resposta SSE: eventos metadata, delta, citation, done, error.
     * Erros de autorização/quota antes do stream viram Problem Details
     * (a validação síncrona acontece via getConversation + reserva no
     * serviço; falhas tardias vão pelo evento error).
     */
    @PostMapping(value = "/conversations/{conversationId}/messages",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter sendMessage(Authentication authentication,
                                  @PathVariable UUID conversationId,
                                  @Valid @RequestBody AiRequests.SendMessageRequest request) {
        UUID actorId = ActorResolver.currentUserId(authentication);
        tutor.preflightSend(actorId, conversationId, request.content(), request.action());
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        AtomicBoolean cancelled = new AtomicBoolean(false);
        emitter.onCompletion(() -> cancelled.set(true));
        emitter.onTimeout(() -> cancelled.set(true));
        emitter.onError(error -> cancelled.set(true));
        executor.execute(() -> {
            try {
                tutor.sendMessage(actorId, conversationId, request.content(), request.action(),
                        request.idempotencyKey(), new SseSink(emitter, cancelled));
                emitter.complete();
            } catch (Exception e) {
                if (!cancelled.get()) {
                    try {
                        emitter.send(SseEmitter.event().name("error")
                                .data(new ErrorEvent(codeOf(e), messageOf(e))));
                    } catch (IOException ignored) {
                        log.debug("cliente desconectou durante SSE");
                    }
                }
                emitter.complete();
            }
        });
        return emitter;
    }

    @GetMapping("/me/usage")
    public AiResponses.UsageResponse usage(Authentication authentication) {
        return AiResponses.UsageResponse.from(
                tutor.usage(ActorResolver.currentUserId(authentication)));
    }

    private static String codeOf(Exception e) {
        String name = e.getClass().getSimpleName();
        return switch (name) {
            case "ForbiddenException" -> "forbidden";
            case "NotFoundException" -> "not_found";
            case "QuotaExceededException" -> "quota_exceeded";
            case "QueueFullException" -> "queue_full";
            case "UnavailableException" -> "unavailable";
            case "IllegalArgumentException" -> "bad_request";
            default -> "internal_error";
        };
    }

    private static String messageOf(Exception e) {
        return switch (codeOf(e)) {
            case "forbidden" -> "Sem permissão";
            case "not_found" -> "Não encontrado";
            case "quota_exceeded" -> "Limite diário de IA excedido";
            case "queue_full" -> "Fila cheia, tente novamente";
            case "unavailable" -> "Serviço indisponível";
            case "bad_request" -> "Requisição inválida";
            default -> "Erro interno";
        };
    }

    public record ErrorEvent(String code, String message) {
    }

    public record DeltaEvent(String text) {
    }

    static final class SseSink implements TutorUseCase.TutorStreamSink {

        private final SseEmitter emitter;
        private final AtomicBoolean cancelled;

        SseSink(SseEmitter emitter, AtomicBoolean cancelled) {
            this.emitter = emitter;
            this.cancelled = cancelled;
        }

        @Override
        public void metadata(TutorUseCase.MetadataEvent event) {
            send("metadata", event);
        }

        @Override
        public void delta(String text) {
            send("delta", new DeltaEvent(text));
        }

        @Override
        public void citation(TutorUseCase.CitationView citation) {
            send("citation", AiResponses.CitationResponse.from(citation));
        }

        @Override
        public void done(TutorUseCase.DoneEvent event) {
            send("done", event);
        }

        @Override
        public void error(String code, String message) {
            send("error", new ErrorEvent(code, message));
        }

        @Override
        public boolean isCancelled() {
            return cancelled.get();
        }

        private void send(String name, Object data) {
            if (cancelled.get()) {
                return;
            }
            try {
                emitter.send(SseEmitter.event().name(name).data(data));
            } catch (IOException | IllegalStateException e) {
                cancelled.set(true);
            }
        }
    }
}

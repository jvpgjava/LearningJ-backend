package br.org.educacao.ai.tutor.application.port.in;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface TutorUseCase {

    record ConversationView(UUID id, UUID courseId, UUID lessonId, String title, String status,
                            Instant createdAt, Instant updatedAt) {
    }

    record CitationView(UUID citationId, UUID materialId, int revision, String locator,
                        boolean revoked) {
    }

    record MessageView(UUID id, String role, String content, String status, String provider,
                       String model, List<CitationView> citations, Instant createdAt) {
    }

    record HistoryPage(List<MessageView> messages, String nextCursor) {
    }

    record UsageView(Instant periodStart, Instant periodEnd, long requestsUsed,
                     long requestBudget, long tokensUsed, long tokenBudget,
                     long estimatedCostMicros, String provider, String model,
                     boolean fallback) {
    }

    record MetadataEvent(UUID conversationId, UUID userMessageId, String provider,
                         String model, boolean fallback, int sourceCount, boolean replayed) {
    }

    record DoneEvent(UUID assistantMessageId, String status, int promptTokens,
                     int completionTokens, long estimatedCostMicros) {
    }

    interface TutorStreamSink {
        void metadata(MetadataEvent event);

        void delta(String text);

        void citation(CitationView citation);

        void done(DoneEvent event);

        void error(String code, String message);

        boolean isCancelled();
    }

    ConversationView createConversation(UUID actorId, UUID courseId, UUID lessonId,
                                        String title);

    List<ConversationView> listConversations(UUID actorId, int limit);

    ConversationView getConversation(UUID actorId, UUID conversationId);

    void deleteConversation(UUID actorId, UUID conversationId);

    HistoryPage history(UUID actorId, UUID conversationId, int limit, String cursor);

    /**
     * Erros antes do primeiro evento são lançados (HTTP 403/404/429/503);
     * depois do metadata, falhas vão pelo evento error do stream.
     */
    /** Valida posse, acesso ao curso e quota sem abrir stream (429/503/403). */
    void preflightSend(UUID actorId, UUID conversationId, String content, String action);

    void sendMessage(UUID actorId, UUID conversationId, String content, String action,
                     String idempotencyKey, TutorStreamSink sink);

    UsageView usage(UUID actorId);

    void receiveMaterialRevoked(UUID eventId, UUID materialId);
}

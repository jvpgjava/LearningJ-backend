package br.org.educacao.ai.quota.application.port.out;

import br.org.educacao.ai.conversation.domain.model.Citation;
import br.org.educacao.ai.conversation.domain.model.Message;
import br.org.educacao.ai.quota.domain.model.QuotaPolicy;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AiStore {

    record StoredConversation(UUID id, UUID ownerId, UUID courseId, UUID lessonId,
                              String title, String status, Instant createdAt,
                              Instant updatedAt) {
    }

    record UsageTotals(long requests, long promptTokens, long completionTokens,
                       long estimatedCostMicros) {

        public long totalTokens() {
            return promptTokens + completionTokens;
        }
    }

    record UsageEntry(UUID userId, UUID conversationId, String provider, String model,
                      int promptTokens, int completionTokens, long estimatedCostMicros,
                      Instant createdAt) {
    }

    void saveConversation(StoredConversation conversation);

    Optional<StoredConversation> findConversation(UUID id);

    List<StoredConversation> listConversations(UUID ownerId, int limit);

    void updateConversationStatus(UUID id, String status);

    void deleteConversationData(UUID conversationId);

    void saveMessage(Message message);

    Optional<Message> findUserMessageByIdempotency(UUID conversationId, String idempotencyKey);

    Optional<Message> findReply(UUID userMessageId);

    List<Message> listMessages(UUID conversationId, int limit, Instant beforeCreatedAt,
                               UUID beforeId);

    void saveCitations(List<Citation> citations);

    List<Citation> listCitations(Collection<UUID> messageIds);

    int revokeCitations(UUID materialId);

    void recordUsage(UsageEntry entry);

    UsageTotals usageSince(UUID userId, Instant since);

    Optional<QuotaPolicy> findPolicy();

    void savePolicy(QuotaPolicy policy);

    boolean inboxContains(UUID eventId);

    void recordInbox(UUID eventId, String eventType, UUID aggregateId);
}

package br.org.educacao.ai.tutor;

import br.org.educacao.ai.conversation.domain.model.Citation;
import br.org.educacao.ai.conversation.domain.model.Message;
import br.org.educacao.ai.quota.application.port.out.AiStore;
import br.org.educacao.ai.quota.domain.model.QuotaPolicy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class FakeAiStore implements AiStore {

    public final Map<UUID, StoredConversation> conversations = new HashMap<>();
    public final List<Message> messages = new ArrayList<>();
    public final List<Citation> citations = new ArrayList<>();
    public final List<UsageEntry> usage = new ArrayList<>();
    public final Set<UUID> inbox = new HashSet<>();
    public QuotaPolicy policy;

    @Override
    public void saveConversation(StoredConversation conversation) {
        conversations.put(conversation.id(), conversation);
    }

    @Override
    public Optional<StoredConversation> findConversation(UUID id) {
        return Optional.ofNullable(conversations.get(id));
    }

    @Override
    public List<StoredConversation> listConversations(UUID ownerId, int limit) {
        return conversations.values().stream()
                .filter(c -> c.ownerId().equals(ownerId) && !"DELETED".equals(c.status()))
                .limit(limit).toList();
    }

    @Override
    public void updateConversationStatus(UUID id, String status) {
        StoredConversation c = conversations.get(id);
        if (c != null) {
            conversations.put(id, new StoredConversation(c.id(), c.ownerId(), c.courseId(),
                    c.lessonId(), c.title(), status, c.createdAt(), Instant.now()));
        }
    }

    @Override
    public void deleteConversationData(UUID conversationId) {
        List<UUID> ids = messages.stream()
                .filter(m -> m.conversationId().equals(conversationId))
                .map(Message::id).toList();
        citations.removeIf(c -> ids.contains(c.messageId()));
        messages.removeIf(m -> m.conversationId().equals(conversationId));
    }

    @Override
    public void saveMessage(Message message) {
        messages.add(message);
    }

    @Override
    public Optional<Message> findUserMessageByIdempotency(UUID conversationId,
                                                          String idempotencyKey) {
        return messages.stream()
                .filter(m -> m.conversationId().equals(conversationId)
                        && idempotencyKey.equals(m.idempotencyKey())
                        && "USER".equals(m.role()))
                .findFirst();
    }

    @Override
    public Optional<Message> findReply(UUID userMessageId) {
        return messages.stream()
                .filter(m -> userMessageId.equals(m.replyToId()))
                .max(Comparator.comparing(Message::createdAt));
    }

    @Override
    public List<Message> listMessages(UUID conversationId, int limit, Instant beforeCreatedAt,
                                      UUID beforeId) {
        return messages.stream()
                .filter(m -> m.conversationId().equals(conversationId))
                .filter(m -> beforeCreatedAt == null
                        || m.createdAt().isBefore(beforeCreatedAt)
                        || (m.createdAt().equals(beforeCreatedAt)
                                && m.id().compareTo(beforeId) < 0))
                .sorted(Comparator.comparing(Message::createdAt).reversed()
                        .thenComparing(Comparator.comparing(Message::id).reversed()))
                .limit(limit).toList();
    }

    @Override
    public void saveCitations(List<Citation> newCitations) {
        citations.addAll(newCitations);
    }

    @Override
    public List<Citation> listCitations(Collection<UUID> messageIds) {
        return citations.stream().filter(c -> messageIds.contains(c.messageId())).toList();
    }

    @Override
    public int revokeCitations(UUID materialId) {
        int affected = 0;
        for (int i = 0; i < citations.size(); i++) {
            Citation c = citations.get(i);
            if (c.materialId().equals(materialId) && !c.revoked()) {
                citations.set(i, new Citation(c.messageId(), c.citationId(), c.materialId(),
                        c.revision(), c.locator(), true));
                affected++;
            }
        }
        return affected;
    }

    @Override
    public void recordUsage(UsageEntry entry) {
        usage.add(entry);
    }

    @Override
    public UsageTotals usageSince(UUID userId, Instant since) {
        List<UsageEntry> entries = usage.stream()
                .filter(e -> e.userId().equals(userId) && !e.createdAt().isBefore(since))
                .toList();
        return new UsageTotals(entries.size(),
                entries.stream().mapToLong(UsageEntry::promptTokens).sum(),
                entries.stream().mapToLong(UsageEntry::completionTokens).sum(),
                entries.stream().mapToLong(UsageEntry::estimatedCostMicros).sum());
    }

    @Override
    public Optional<QuotaPolicy> findPolicy() {
        return Optional.ofNullable(policy);
    }

    @Override
    public void savePolicy(QuotaPolicy newPolicy) {
        policy = newPolicy;
    }

    @Override
    public boolean inboxContains(UUID eventId) {
        return inbox.contains(eventId);
    }

    @Override
    public void recordInbox(UUID eventId, String eventType, UUID aggregateId) {
        inbox.add(eventId);
    }
}

package br.org.educacao.ai.quota.adapters.out.persistence;

import br.org.educacao.ai.conversation.domain.model.Citation;
import br.org.educacao.ai.conversation.domain.model.Message;
import br.org.educacao.ai.quota.application.port.out.AiStore;
import br.org.educacao.ai.quota.domain.model.QuotaPolicy;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAiStore implements AiStore {

    private final JdbcTemplate jdbc;

    public JdbcAiStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void saveConversation(StoredConversation c) {
        jdbc.update("""
                INSERT INTO ai_conversation (id, owner_id, course_id, lesson_id, title,
                    status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, c.id(), c.ownerId(), c.courseId(), c.lessonId(), c.title(), c.status(),
                Timestamp.from(c.createdAt()), Timestamp.from(c.updatedAt()));
    }

    @Override
    public Optional<StoredConversation> findConversation(UUID id) {
        return jdbc.query("SELECT * FROM ai_conversation WHERE id = ?",
                JdbcAiStore::mapConversation, id).stream().findFirst();
    }

    @Override
    public List<StoredConversation> listConversations(UUID ownerId, int limit) {
        return jdbc.query("""
                SELECT * FROM ai_conversation
                WHERE owner_id = ? AND status <> 'DELETED'
                ORDER BY updated_at DESC LIMIT ?
                """, JdbcAiStore::mapConversation, ownerId, limit);
    }

    @Override
    public void updateConversationStatus(UUID id, String status) {
        jdbc.update("UPDATE ai_conversation SET status = ?, updated_at = now() WHERE id = ?",
                status, id);
    }

    @Override
    public void deleteConversationData(UUID conversationId) {
        jdbc.update("""
                DELETE FROM ai_message_citation WHERE message_id IN
                    (SELECT id FROM ai_message WHERE conversation_id = ?)
                """, conversationId);
        jdbc.update("DELETE FROM ai_message WHERE conversation_id = ?", conversationId);
    }

    @Override
    public void saveMessage(Message m) {
        jdbc.update("""
                INSERT INTO ai_message (id, conversation_id, role, content, status, provider,
                    model, prompt_tokens, completion_tokens, idempotency_key, reply_to_id,
                    created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, m.id(), m.conversationId(), m.role(), m.content(), m.status(),
                m.provider(), m.model(), m.promptTokens(), m.completionTokens(),
                m.idempotencyKey(), m.replyToId(), Timestamp.from(m.createdAt()));
        jdbc.update("UPDATE ai_conversation SET updated_at = now() WHERE id = ?",
                m.conversationId());
    }

    @Override
    public Optional<Message> findUserMessageByIdempotency(UUID conversationId,
                                                          String idempotencyKey) {
        return jdbc.query("""
                SELECT * FROM ai_message
                WHERE conversation_id = ? AND idempotency_key = ? AND role = 'USER'
                """, JdbcAiStore::mapMessage, conversationId, idempotencyKey)
                .stream().findFirst();
    }

    @Override
    public Optional<Message> findReply(UUID userMessageId) {
        return jdbc.query("""
                SELECT * FROM ai_message WHERE reply_to_id = ? ORDER BY created_at DESC LIMIT 1
                """, JdbcAiStore::mapMessage, userMessageId).stream().findFirst();
    }

    @Override
    public List<Message> listMessages(UUID conversationId, int limit, Instant beforeCreatedAt,
                                      UUID beforeId) {
        if (beforeCreatedAt == null) {
            return jdbc.query("""
                    SELECT * FROM ai_message WHERE conversation_id = ?
                    ORDER BY created_at DESC, id DESC LIMIT ?
                    """, JdbcAiStore::mapMessage, conversationId, limit);
        }
        return jdbc.query("""
                SELECT * FROM ai_message WHERE conversation_id = ?
                  AND (created_at < ? OR (created_at = ? AND id < ?))
                ORDER BY created_at DESC, id DESC LIMIT ?
                """, JdbcAiStore::mapMessage, conversationId, Timestamp.from(beforeCreatedAt),
                Timestamp.from(beforeCreatedAt), beforeId, limit);
    }

    @Override
    public void saveCitations(List<Citation> citations) {
        for (Citation citation : citations) {
            jdbc.update("""
                    INSERT INTO ai_message_citation (message_id, citation_id, material_id,
                        revision, locator, revoked)
                    VALUES (?, ?, ?, ?, ?, ?)
                    ON CONFLICT (message_id, citation_id) DO NOTHING
                    """, citation.messageId(), citation.citationId(), citation.materialId(),
                    citation.revision(), citation.locator(), citation.revoked());
        }
    }

    @Override
    public List<Citation> listCitations(Collection<UUID> messageIds) {
        if (messageIds.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", messageIds.stream().map(id -> "?").toList());
        return jdbc.query("SELECT * FROM ai_message_citation WHERE message_id IN ("
                        + placeholders + ")",
                (rs, row) -> new Citation(rs.getObject("message_id", UUID.class),
                        rs.getObject("citation_id", UUID.class),
                        rs.getObject("material_id", UUID.class), rs.getInt("revision"),
                        rs.getString("locator"), rs.getBoolean("revoked")),
                messageIds.toArray());
    }

    @Override
    public int revokeCitations(UUID materialId) {
        return jdbc.update("""
                UPDATE ai_message_citation SET revoked = TRUE
                WHERE material_id = ? AND revoked = FALSE
                """, materialId);
    }

    @Override
    public void recordUsage(UsageEntry entry) {
        jdbc.update("""
                INSERT INTO ai_usage_ledger (id, user_id, conversation_id, provider, model,
                    prompt_tokens, completion_tokens, estimated_cost_micros, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), entry.userId(), entry.conversationId(),
                entry.provider(), entry.model(), entry.promptTokens(),
                entry.completionTokens(), entry.estimatedCostMicros(),
                Timestamp.from(entry.createdAt()));
    }

    @Override
    public UsageTotals usageSince(UUID userId, Instant since) {
        return jdbc.queryForObject("""
                SELECT count(*) AS requests,
                       COALESCE(sum(prompt_tokens), 0) AS prompt_tokens,
                       COALESCE(sum(completion_tokens), 0) AS completion_tokens,
                       COALESCE(sum(estimated_cost_micros), 0) AS cost
                FROM ai_usage_ledger WHERE user_id = ? AND created_at >= ?
                """, (rs, row) -> new UsageTotals(rs.getLong("requests"),
                        rs.getLong("prompt_tokens"), rs.getLong("completion_tokens"),
                        rs.getLong("cost")),
                userId, Timestamp.from(since));
    }

    @Override
    public Optional<QuotaPolicy> findPolicy() {
        return jdbc.query("SELECT * FROM ai_quota_policy WHERE id = 1",
                (rs, row) -> new QuotaPolicy(rs.getLong("daily_token_budget"),
                        rs.getLong("daily_request_budget"),
                        rs.getInt("max_concurrent_per_user"),
                        rs.getInt("max_output_tokens"),
                        rs.getTimestamp("updated_at").toInstant(),
                        rs.getObject("updated_by", UUID.class)))
                .stream().findFirst();
    }

    @Override
    public void savePolicy(QuotaPolicy policy) {
        jdbc.update("""
                INSERT INTO ai_quota_policy (id, daily_token_budget, daily_request_budget,
                    max_concurrent_per_user, max_output_tokens, updated_at, updated_by)
                VALUES (1, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET
                    daily_token_budget = EXCLUDED.daily_token_budget,
                    daily_request_budget = EXCLUDED.daily_request_budget,
                    max_concurrent_per_user = EXCLUDED.max_concurrent_per_user,
                    max_output_tokens = EXCLUDED.max_output_tokens,
                    updated_at = EXCLUDED.updated_at,
                    updated_by = EXCLUDED.updated_by
                """, policy.dailyTokenBudget(), policy.dailyRequestBudget(),
                policy.maxConcurrentPerUser(), policy.maxOutputTokens(),
                Timestamp.from(policy.updatedAt()), policy.updatedBy());
    }

    @Override
    public boolean inboxContains(UUID eventId) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM inbox WHERE event_id = ?", Integer.class, eventId);
        return count != null && count > 0;
    }

    @Override
    public void recordInbox(UUID eventId, String eventType, UUID aggregateId) {
        jdbc.update("""
                INSERT INTO inbox (event_id, event_type, aggregate_id, processed_at)
                VALUES (?, ?, ?, now())
                ON CONFLICT (event_id) DO NOTHING
                """, eventId, eventType, aggregateId);
    }

    private static StoredConversation mapConversation(ResultSet rs, int row)
            throws SQLException {
        return new StoredConversation(rs.getObject("id", UUID.class),
                rs.getObject("owner_id", UUID.class), rs.getObject("course_id", UUID.class),
                rs.getObject("lesson_id", UUID.class), rs.getString("title"),
                rs.getString("status"), rs.getTimestamp("created_at").toInstant(),
                rs.getTimestamp("updated_at").toInstant());
    }

    private static Message mapMessage(ResultSet rs, int row) throws SQLException {
        return new Message(rs.getObject("id", UUID.class),
                rs.getObject("conversation_id", UUID.class), rs.getString("role"),
                rs.getString("content"), rs.getString("status"), rs.getString("provider"),
                rs.getString("model"), rs.getInt("prompt_tokens"),
                rs.getInt("completion_tokens"), rs.getString("idempotency_key"),
                rs.getObject("reply_to_id", UUID.class),
                rs.getTimestamp("created_at").toInstant());
    }
}

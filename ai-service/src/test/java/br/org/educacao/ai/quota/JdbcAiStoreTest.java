package br.org.educacao.ai.quota;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.ai.conversation.domain.model.Citation;
import br.org.educacao.ai.conversation.domain.model.Message;
import br.org.educacao.ai.quota.adapters.out.persistence.JdbcAiStore;
import br.org.educacao.ai.quota.application.port.out.AiStore;
import br.org.educacao.ai.quota.domain.model.QuotaPolicy;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.stubbing.Answer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

class JdbcAiStoreTest {

    private JdbcTemplate jdbc;
    private JdbcAiStore store;
    private final UUID conversationId = UUID.randomUUID();
    private final UUID ownerId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        jdbc = mock(JdbcTemplate.class);
        store = new JdbcAiStore(jdbc);
    }

    private ResultSet row(Map<String, Object> values) throws Exception {
        ResultSet rs = mock(ResultSet.class, org.mockito.Mockito.withSettings().lenient());
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            String column = entry.getKey();
            Object value = entry.getValue();
            when(rs.getObject(column)).thenReturn(value);
            if (value instanceof UUID uuid) {
                when(rs.getObject(eq(column), eq(UUID.class))).thenReturn(uuid);
            }
            when(rs.getString(column)).thenReturn(value == null ? null : value.toString());
            if (value instanceof Number number) {
                when(rs.getInt(column)).thenReturn(number.intValue());
                when(rs.getLong(column)).thenReturn(number.longValue());
            }
            if (value instanceof Boolean bool) {
                when(rs.getBoolean(column)).thenReturn(bool);
            }
            if (value instanceof Instant instant) {
                when(rs.getTimestamp(column)).thenReturn(Timestamp.from(instant));
            }
        }
        return rs;
    }

    @SuppressWarnings("unchecked")
    private <T> Answer<List<T>> oneRow(Map<String, Object> values) {
        return invocation -> {
            RowMapper<T> mapper = invocation.getArgument(1);
            return List.of(mapper.mapRow(row(values), 0));
        };
    }

    @Test
    void escritaUsaParametrosPreparados() {
        Instant now = Instant.now();
        store.saveConversation(new AiStore.StoredConversation(conversationId, ownerId,
                UUID.randomUUID(), null, "Título", "ACTIVE", now, now));
        store.updateConversationStatus(conversationId, "DELETED");
        store.deleteConversationData(conversationId);
        Message message = new Message(UUID.randomUUID(), conversationId, "USER", "oi?",
                "COMPLETED", null, null, 0, 0, "chave", null, now);
        store.saveMessage(message);
        store.saveCitations(List.of(new Citation(message.id(), UUID.randomUUID(),
                UUID.randomUUID(), 1, "seção: Um", false)));
        store.revokeCitations(UUID.randomUUID());
        store.recordUsage(new AiStore.UsageEntry(ownerId, conversationId,
                "offline-extractive", "none", 10, 5, 0, now));
        store.savePolicy(new QuotaPolicy(50000, 100, 2, 1024, now, ownerId));
        store.recordInbox(UUID.randomUUID(), "education.material.revoked.v1",
                UUID.randomUUID());
        verify(jdbc, org.mockito.Mockito.atLeast(10)).update(anyString(), any(Object[].class));
    }

    @Test
    void leituraMapeiaConversaMensagemCitacaoEPolitica() throws Exception {
        Instant now = Instant.now();
        UUID courseId = UUID.randomUUID();
        Map<String, Object> conversationRow = Map.ofEntries(
                Map.entry("id", conversationId), Map.entry("owner_id", ownerId),
                Map.entry("course_id", courseId), Map.entry("title", "Título"),
                Map.entry("status", "ACTIVE"), Map.entry("created_at", now),
                Map.entry("updated_at", now));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(conversationId)))
                .thenAnswer(oneRow(conversationRow));
        assertEquals(courseId, store.findConversation(conversationId).orElseThrow().courseId());

        UUID messageId = UUID.randomUUID();
        Map<String, Object> messageRow = Map.ofEntries(
                Map.entry("id", messageId), Map.entry("conversation_id", conversationId),
                Map.entry("role", "ASSISTANT"), Map.entry("content", "Resposta"),
                Map.entry("status", "COMPLETED"), Map.entry("provider", "offline-extractive"),
                Map.entry("model", "none"), Map.entry("prompt_tokens", 10),
                Map.entry("completion_tokens", 5), Map.entry("created_at", now));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(conversationId), eq(20)))
                .thenAnswer(oneRow(messageRow));
        assertEquals("Resposta", store.listMessages(conversationId, 20, null, null)
                .get(0).content());

        Map<String, Object> citationRow = Map.ofEntries(
                Map.entry("message_id", messageId), Map.entry("citation_id", UUID.randomUUID()),
                Map.entry("material_id", UUID.randomUUID()), Map.entry("revision", 2),
                Map.entry("locator", "seção: Dois"), Map.entry("revoked", true));
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(citationRow));
        assertTrue(store.listCitations(List.of(messageId)).get(0).revoked());
        assertTrue(store.listCitations(List.of()).isEmpty());

        Map<String, Object> policyRow = Map.ofEntries(
                Map.entry("daily_token_budget", 50000L),
                Map.entry("daily_request_budget", 100L),
                Map.entry("max_concurrent_per_user", 2),
                Map.entry("max_output_tokens", 1024),
                Map.entry("updated_at", now), Map.entry("updated_by", ownerId));
        when(jdbc.query(anyString(), any(RowMapper.class))).thenAnswer(oneRow(policyRow));
        assertEquals(50000, store.findPolicy().orElseThrow().dailyTokenBudget());
    }

    @Test
    void usoAgregadoEInbox() {
        when(jdbc.queryForObject(anyString(), any(RowMapper.class), eq(ownerId),
                any(Timestamp.class)))
                .thenAnswer(invocation -> {
                    RowMapper<?> mapper = invocation.getArgument(1);
                    return mapper.mapRow(row(Map.of(
                            "requests", 3L, "prompt_tokens", 100L,
                            "completion_tokens", 50L, "cost", 0L)), 0);
                });
        var totals = store.usageSince(ownerId, Instant.now());
        assertEquals(150, totals.totalTokens());
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(UUID.class)))
                .thenReturn(1);
        assertTrue(store.inboxContains(UUID.randomUUID()));
    }
}

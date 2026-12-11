package br.org.educacao.identity.shared.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class OutboxJdbcAdapterTest {

    @Mock
    JdbcTemplate jdbc;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void publishInsereEnvelopeJsonb() {
        OutboxJdbcAdapter adapter = new OutboxJdbcAdapter(jdbc, mapper);
        UUID aggregateId = UUID.randomUUID();
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        adapter.publish("identity.user.registered.v1", aggregateId, "user_profile",
                Map.of("subject", "sub-1"), null);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> argsCaptor = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(sqlCaptor.capture(), argsCaptor.capture());
        assertTrue(sqlCaptor.getValue().contains("INSERT INTO outbox"));
        String json = (String) argsCaptor.getValue()[4];
        assertTrue(json.contains("identity.user.registered.v1"));
        assertTrue(json.contains(aggregateId.toString()));
    }

    @Test
    void publishComCorrelationIdIncluiNoEnvelope() {
        OutboxJdbcAdapter adapter = new OutboxJdbcAdapter(jdbc, mapper);
        UUID correlationId = UUID.randomUUID();
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        adapter.publish("identity.access.changed.v1", UUID.randomUUID(), "user_profile",
                Map.of("revision", "3"), correlationId);

        ArgumentCaptor<Object[]> argsCaptor = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(anyString(), argsCaptor.capture());
        String json = (String) argsCaptor.getValue()[4];
        assertTrue(json.contains("identity.access.changed.v1"));
        assertTrue(json.contains(correlationId.toString()));
    }
}

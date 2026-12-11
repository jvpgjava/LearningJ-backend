package br.org.educacao.identity.shared.adapters.out.persistence;

import br.org.educacao.identity.shared.application.port.out.OutboxPort;
import tools.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class OutboxJdbcAdapter implements OutboxPort {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public OutboxJdbcAdapter(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Override
    public void publish(String eventType, UUID aggregateId, String aggregateType,
                        Map<String, Object> payload, UUID correlationId) {
        UUID eventId = UUID.randomUUID();
        Map<String, Object> envelope = new HashMap<>();
        envelope.put("eventId", eventId.toString());
        envelope.put("eventType", eventType);
        envelope.put("schemaVersion", 1);
        envelope.put("occurredAt", Instant.now().toString());
        envelope.put("producer", "identity-service");
        envelope.put("aggregateId", aggregateId.toString());
        envelope.put("aggregateVersion", 1);
        envelope.put("correlationId", correlationId == null ? null : correlationId.toString());
        envelope.put("causationId", null);
        envelope.put("payload", payload);
        String json = mapper.writeValueAsString(envelope);
        jdbc.update("INSERT INTO outbox (id, aggregate_id, aggregate_type, event_type, "
                        + "schema_version, payload, correlation_id, occurred_at) "
                        + "VALUES (?, ?, ?, ?, 1, ?::jsonb, ?, now())",
                eventId, aggregateId, aggregateType, eventType, json, correlationId);
    }
}

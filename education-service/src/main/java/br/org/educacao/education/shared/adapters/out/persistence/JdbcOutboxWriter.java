package br.org.educacao.education.shared.adapters.out.persistence;

import br.org.educacao.education.shared.application.port.out.OutboxPort;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcOutboxWriter implements OutboxPort {

    private final JdbcTemplate jdbc;

    public JdbcOutboxWriter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void publish(UUID aggregateId, String aggregateType, String eventType,
                        String payloadJson) {
        jdbc.update("""
                INSERT INTO outbox (id, aggregate_id, aggregate_type, event_type,
                    schema_version, payload, occurred_at)
                VALUES (?, ?, ?, ?, 1, ?::jsonb, ?)
                """,
                UUID.randomUUID(), aggregateId, aggregateType, eventType, payloadJson,
                Instant.now());
    }
}

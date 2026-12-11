package br.org.educacao.identity.shared.application.port.out;

import java.util.Map;
import java.util.UUID;

public interface OutboxPort {

    void publish(String eventType, UUID aggregateId, String aggregateType,
                 Map<String, Object> payload, UUID correlationId);
}

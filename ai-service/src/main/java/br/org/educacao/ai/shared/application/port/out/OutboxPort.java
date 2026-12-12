package br.org.educacao.ai.shared.application.port.out;

import java.util.UUID;

public interface OutboxPort {

    void publish(UUID aggregateId, String aggregateType, String eventType, String payloadJson);
}

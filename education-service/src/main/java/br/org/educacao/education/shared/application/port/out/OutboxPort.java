package br.org.educacao.education.shared.application.port.out;

import java.util.UUID;

/**
 * Outbox transacional: o evento é gravado na mesma transação do dado.
 * Um poller publica no Kafka (education.course.published.v1 etc.);
 * sem poller, o evento fica registrado e não é perdido.
 */
public interface OutboxPort {

    void publish(UUID aggregateId, String aggregateType, String eventType, String payloadJson);
}

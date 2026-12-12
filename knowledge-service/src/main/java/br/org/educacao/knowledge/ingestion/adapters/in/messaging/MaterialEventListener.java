package br.org.educacao.knowledge.ingestion.adapters.in.messaging;

import br.org.educacao.knowledge.ingestion.application.port.in.IngestionUseCase;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consome eventos de material do education-service. O payload é mínimo;
 * os dados autoritativos (checksum, storageKey, elegibilidade) são sempre
 * reconferidos via contrato interno, nunca confiados do evento.
 */
@Component
public class MaterialEventListener {

    private static final Logger log = LoggerFactory.getLogger(MaterialEventListener.class);
    private static final Pattern UUID_FIELD =
            Pattern.compile("\"(\\w+)\"\\s*:\\s*\"([0-9a-fA-F-]{36})\"");

    private final IngestionUseCase ingestion;

    public MaterialEventListener(IngestionUseCase ingestion) {
        this.ingestion = ingestion;
    }

    @KafkaListener(topics = "education.material.validated.v1",
            groupId = "${knowledge.kafka.group-id:knowledge-service}")
    public void onMaterialValidated(String payload) {
        UUID materialId = field(payload, "materialId");
        if (materialId == null) {
            log.warn("evento material.validated sem materialId; ignorado");
            return;
        }
        ingestion.receiveValidated(field(payload, "eventId"), materialId,
                field(payload, "organizationId"));
    }

    @KafkaListener(topics = "education.material.revoked.v1",
            groupId = "${knowledge.kafka.group-id:knowledge-service}")
    public void onMaterialRevoked(String payload) {
        UUID materialId = field(payload, "materialId");
        if (materialId == null) {
            log.warn("evento material.revoked sem materialId; ignorado");
            return;
        }
        ingestion.receiveRevoked(field(payload, "eventId"), materialId);
    }

    static UUID field(String payload, String name) {
        if (payload == null) {
            return null;
        }
        Matcher matcher = UUID_FIELD.matcher(payload);
        while (matcher.find()) {
            if (matcher.group(1).equals(name)) {
                try {
                    return UUID.fromString(matcher.group(2));
                } catch (IllegalArgumentException e) {
                    return null;
                }
            }
        }
        return null;
    }
}

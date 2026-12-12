package br.org.educacao.ai.tutor.adapters.in.messaging;

import br.org.educacao.ai.tutor.application.port.in.TutorUseCase;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Revogação de material marca citações históricas como revogadas. */
@Component
public class MaterialRevokedListener {

    private static final Logger log = LoggerFactory.getLogger(MaterialRevokedListener.class);
    private static final Pattern UUID_FIELD =
            Pattern.compile("\"(\\w+)\"\\s*:\\s*\"([0-9a-fA-F-]{36})\"");

    private final TutorUseCase tutor;

    public MaterialRevokedListener(TutorUseCase tutor) {
        this.tutor = tutor;
    }

    @KafkaListener(topics = "education.material.revoked.v1",
            groupId = "${ai.kafka.group-id:ai-service}")
    public void onMaterialRevoked(String payload) {
        UUID materialId = field(payload, "materialId");
        if (materialId == null) {
            log.warn("evento material.revoked sem materialId; ignorado");
            return;
        }
        tutor.receiveMaterialRevoked(field(payload, "eventId"), materialId);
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

package br.org.educacao.knowledge.shared.application.port.out;

import java.util.UUID;

/** Consulta ao identity-service (POST /internal/v1/access/check), fail-closed. */
public interface AuthorizationPort {

    boolean isAllowed(UUID userId, String action, String scopeType, UUID scopeId);
}

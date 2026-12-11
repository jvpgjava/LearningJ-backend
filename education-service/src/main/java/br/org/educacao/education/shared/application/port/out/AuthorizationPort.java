package br.org.educacao.education.shared.application.port.out;

import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import java.util.UUID;

/**
 * Autorização consultada na fonte autoritativa (identity-service,
 * POST /internal/v1/access/check). Qualquer falha de comunicação nega
 * o acesso (fail-closed): projeções locais nunca concedem acesso.
 */
public interface AuthorizationPort {

    boolean isAllowed(UUID userId, String action, String scopeType, UUID scopeId);

    default void require(UUID userId, String action, String scopeType, UUID scopeId) {
        if (!isAllowed(userId, action, scopeType, scopeId)) {
            throw new ForbiddenException("sem permissão para " + action);
        }
    }
}

package br.org.educacao.identity.access.application.port.in;

import br.org.educacao.identity.access.domain.model.AccessDecision;
import br.org.educacao.identity.access.domain.model.ScopeType;
import java.util.UUID;

public interface AccessCheckUseCase {

    AccessDecision check(UUID userId, String action, ScopeType scopeType, UUID scopeId);
}

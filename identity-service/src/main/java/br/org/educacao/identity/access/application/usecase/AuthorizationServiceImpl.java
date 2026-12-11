package br.org.educacao.identity.access.application.usecase;

import br.org.educacao.identity.access.application.port.in.AccessCheckUseCase;
import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.access.domain.model.AccessDecision;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.shared.domain.exception.ForbiddenException;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class AuthorizationServiceImpl implements AuthorizationService {

    private final AccessCheckUseCase accessCheck;

    public AuthorizationServiceImpl(AccessCheckUseCase accessCheck) {
        this.accessCheck = accessCheck;
    }

    @Override
    public void require(UUID userId, String action, String scopeType, UUID scopeId) {
        if (!isAllowed(userId, action, scopeType, scopeId)) {
            throw new ForbiddenException("sem permissão para " + action);
        }
    }

    @Override
    public boolean isAllowed(UUID userId, String action, String scopeType, UUID scopeId) {
        ScopeType type;
        try {
            type = scopeType == null ? ScopeType.GLOBAL : ScopeType.valueOf(scopeType);
        } catch (IllegalArgumentException e) {
            return false;
        }
        AccessDecision decision = accessCheck.check(userId, action, type, scopeId);
        return decision.allowed();
    }
}

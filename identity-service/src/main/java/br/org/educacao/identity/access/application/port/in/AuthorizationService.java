package br.org.educacao.identity.access.application.port.in;

import java.util.Set;
import java.util.UUID;

public interface AuthorizationService {

    void require(UUID userId, String action, String scopeType, UUID scopeId);

    boolean isAllowed(UUID userId, String action, String scopeType, UUID scopeId);
}

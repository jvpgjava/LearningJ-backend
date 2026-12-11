package br.org.educacao.identity.access.application.port.in;

import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.ScopeType;
import java.time.Instant;
import java.util.UUID;

public interface GrantRoleUseCase {

    Grant assign(UUID grantorId, UUID targetUserId, String roleCode,
                 ScopeType scopeType, UUID scopeId, Instant startsAt, Instant expiresAt);
}

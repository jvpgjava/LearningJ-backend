package br.org.educacao.identity.access.application.port.out;

import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.ScopeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GrantRepository {

    Optional<Grant> findById(UUID id);

    List<Grant> findByUserId(UUID userId);

    Optional<Grant> findActive(UUID userId, String roleCode, ScopeType scopeType, UUID scopeId);

    Grant save(Grant grant);
}

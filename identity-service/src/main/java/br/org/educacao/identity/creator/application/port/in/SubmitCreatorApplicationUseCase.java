package br.org.educacao.identity.creator.application.port.in;

import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.creator.domain.model.CreatorApplication;
import java.util.UUID;

public interface SubmitCreatorApplicationUseCase {

    CreatorApplication submit(UUID userId, String requestedRole, String justification,
                              ScopeType scopeType, UUID scopeId);
}

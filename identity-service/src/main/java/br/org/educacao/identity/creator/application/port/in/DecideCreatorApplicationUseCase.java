package br.org.educacao.identity.creator.application.port.in;

import br.org.educacao.identity.creator.domain.model.ApplicationStatus;
import br.org.educacao.identity.creator.domain.model.CreatorApplication;
import java.util.UUID;

public interface DecideCreatorApplicationUseCase {

    CreatorApplication decide(UUID reviewerId, UUID applicationId, ApplicationStatus decision);
}

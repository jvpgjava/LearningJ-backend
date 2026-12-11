package br.org.educacao.identity.creator.application.usecase;

import br.org.educacao.identity.creator.application.port.in.SubmitCreatorApplicationUseCase;
import br.org.educacao.identity.creator.application.port.out.CreatorApplicationRepository;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.creator.domain.model.ApplicationStatus;
import br.org.educacao.identity.creator.domain.model.CreatorApplication;
import br.org.educacao.identity.shared.domain.exception.ConflictException;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubmitCreatorApplicationService implements SubmitCreatorApplicationUseCase {

    private final CreatorApplicationRepository applications;
    private final Clock clock;

    public SubmitCreatorApplicationService(CreatorApplicationRepository applications, Clock clock) {
        this.applications = applications;
        this.clock = clock;
    }

    @Override
    @Transactional
    public CreatorApplication submit(UUID userId, String requestedRole, String justification,
                                     ScopeType scopeType, UUID scopeId) {
        if (applications.findPendingByUserAndRole(userId, requestedRole).isPresent()) {
            throw new ConflictException("já existe pedido pendente para este papel");
        }
        return applications.save(new CreatorApplication(UUID.randomUUID(), userId, requestedRole,
                justification, scopeType, scopeId, ApplicationStatus.PENDING, null, null,
                clock.instant()));
    }
}

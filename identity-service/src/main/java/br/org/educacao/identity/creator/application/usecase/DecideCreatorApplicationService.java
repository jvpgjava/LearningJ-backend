package br.org.educacao.identity.creator.application.usecase;

import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.access.application.port.in.GrantRoleUseCase;
import br.org.educacao.identity.access.application.port.in.SystemGrantUseCase;
import br.org.educacao.identity.creator.application.port.in.DecideCreatorApplicationUseCase;
import br.org.educacao.identity.creator.application.port.out.CreatorApplicationRepository;
import br.org.educacao.identity.creator.domain.model.ApplicationStatus;
import br.org.educacao.identity.creator.domain.model.CreatorApplication;
import br.org.educacao.identity.audit.domain.model.AuditEntry;
import br.org.educacao.identity.shared.application.port.out.AuditPort;
import br.org.educacao.identity.shared.domain.exception.ForbiddenException;
import br.org.educacao.identity.shared.domain.exception.NotFoundException;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DecideCreatorApplicationService implements DecideCreatorApplicationUseCase {

    private final CreatorApplicationRepository applications;
    private final SystemGrantUseCase systemGrant;
    private final AuthorizationService authorization;
    private final AuditPort audit;
    private final Clock clock;

    public DecideCreatorApplicationService(CreatorApplicationRepository applications,
                                           SystemGrantUseCase systemGrant,
                                           AuthorizationService authorization,
                                           AuditPort audit, Clock clock) {
        this.applications = applications;
        this.systemGrant = systemGrant;
        this.authorization = authorization;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional
    public CreatorApplication decide(UUID reviewerId, UUID applicationId, ApplicationStatus decision) {
        CreatorApplication application = applications.findById(applicationId)
                .orElseThrow(() -> new NotFoundException("pedido não encontrado"));
        if (reviewerId.equals(application.userId())) {
            throw new ForbiddenException("autoaprovação proibida");
        }
        authorization.require(reviewerId, "creator:review",
                application.scopeType().name(), application.scopeId());
        CreatorApplication decided = applications.save(application.decide(decision, reviewerId, clock.instant()));
        audit.record(new AuditEntry(UUID.randomUUID(), reviewerId, "creator_application.decide",
                "creator_application", decided.id(),
                "decision=" + decision.name() + " role=" + decided.requestedRole(), clock.instant()));
        if (decision == ApplicationStatus.APPROVED) {
            systemGrant.grant(reviewerId, decided.userId(), decided.requestedRole(),
                    decided.scopeType(), decided.scopeId(), clock.instant(), null);
        }
        return decided;
    }
}

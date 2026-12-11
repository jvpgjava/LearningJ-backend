package br.org.educacao.identity.access.application.usecase;

import br.org.educacao.identity.access.application.port.in.RevokeGrantUseCase;
import br.org.educacao.identity.access.application.port.out.GrantRepository;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.audit.domain.model.AuditEntry;
import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.shared.application.port.out.AuditPort;
import br.org.educacao.identity.shared.application.port.out.OutboxPort;
import br.org.educacao.identity.shared.domain.exception.ForbiddenException;
import br.org.educacao.identity.shared.domain.exception.NotFoundException;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RevokeGrantService implements RevokeGrantUseCase {

    private final GrantRepository grants;
    private final UserProfileRepository profiles;
    private final AuthorizationServiceImpl authorization;
    private final OutboxPort outbox;
    private final AuditPort audit;
    private final Clock clock;

    public RevokeGrantService(GrantRepository grants, UserProfileRepository profiles,
                              AuthorizationServiceImpl authorization, OutboxPort outbox,
                              AuditPort audit, Clock clock) {
        this.grants = grants;
        this.profiles = profiles;
        this.authorization = authorization;
        this.outbox = outbox;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void revoke(UUID grantorId, UUID grantId) {
        Grant grant = grants.findById(grantId)
                .orElseThrow(() -> new NotFoundException("grant não encontrado"));
        if (!authorization.isAllowed(grantorId, "role:assign",
                grant.scopeType().name(), grant.scopeId())) {
            throw new ForbiddenException("revogação não permitida");
        }
        if (grant.isRevoked()) {
            return;
        }
        Grant revoked = grants.save(grant.revoke(clock.instant()));
        profiles.findById(revoked.userId()).ifPresent(target -> {
            profiles.incrementAccessRevision(target.id());
            audit.record(new AuditEntry(UUID.randomUUID(), grantorId, "grant.revoke",
                    "grant", revoked.id(), "role=" + revoked.roleCode(), clock.instant()));
            outbox.publish("identity.access.changed.v1", target.id(), "user_profile",
                    Map.of("subjectId", target.id().toString(),
                            "scopeType", revoked.scopeType().name(),
                            "scopeId", revoked.scopeId() == null ? "" : revoked.scopeId().toString(),
                            "revision", String.valueOf(target.accessRevision() + 1)),
                    null);
        });
    }
}

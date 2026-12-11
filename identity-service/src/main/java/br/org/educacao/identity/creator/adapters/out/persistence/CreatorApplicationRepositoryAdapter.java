package br.org.educacao.identity.creator.adapters.out.persistence;

import br.org.educacao.identity.creator.adapters.out.persistence.entity.CreatorApplicationEntity;
import br.org.educacao.identity.creator.adapters.out.persistence.repository.CreatorApplicationJpaRepository;
import br.org.educacao.identity.creator.application.port.out.CreatorApplicationRepository;
import br.org.educacao.identity.creator.domain.model.ApplicationStatus;
import br.org.educacao.identity.creator.domain.model.CreatorApplication;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
public class CreatorApplicationRepositoryAdapter implements CreatorApplicationRepository {

    private final CreatorApplicationJpaRepository jpa;

    public CreatorApplicationRepositoryAdapter(CreatorApplicationJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<CreatorApplication> findById(UUID id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<CreatorApplication> findPendingByUserAndRole(UUID userId, String requestedRole) {
        return jpa.findByUserIdAndRequestedRoleAndStatus(userId, requestedRole, ApplicationStatus.PENDING)
                .map(this::toDomain);
    }

    @Override
    public List<CreatorApplication> findPending(int page, int size) {
        return jpa.findByStatusOrderByCreatedAtAsc(ApplicationStatus.PENDING,
                        PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public List<CreatorApplication> findByUserId(UUID userId) {
        return jpa.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::toDomain).toList();
    }

    @Override
    public CreatorApplication save(CreatorApplication application) {
        CreatorApplicationEntity entity = jpa.findById(application.id())
                .orElseGet(() -> new CreatorApplicationEntity(application.id(), application.userId(),
                        application.requestedRole(), application.justification(),
                        application.scopeType(), application.scopeId(), application.status(),
                        application.decidedBy(), application.decidedAt(), application.createdAt()));
        entity.setStatus(application.status());
        entity.setDecidedBy(application.decidedBy());
        entity.setDecidedAt(application.decidedAt());
        return toDomain(jpa.save(entity));
    }

    private CreatorApplication toDomain(CreatorApplicationEntity entity) {
        return new CreatorApplication(entity.getId(), entity.getUserId(), entity.getRequestedRole(),
                entity.getJustification(), entity.getScopeType(), entity.getScopeId(),
                entity.getStatus(), entity.getDecidedBy(), entity.getDecidedAt(),
                entity.getCreatedAt());
    }
}

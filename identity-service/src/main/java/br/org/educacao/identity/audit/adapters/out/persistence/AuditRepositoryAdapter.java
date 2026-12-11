package br.org.educacao.identity.audit.adapters.out.persistence;

import br.org.educacao.identity.audit.adapters.out.persistence.entity.AuditEntryEntity;
import br.org.educacao.identity.audit.adapters.out.persistence.repository.AuditEntryJpaRepository;
import br.org.educacao.identity.audit.application.port.out.AuditRepository;
import br.org.educacao.identity.audit.domain.model.AuditEntry;
import br.org.educacao.identity.shared.application.port.out.PageResult;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

@Component
public class AuditRepositoryAdapter implements AuditRepository {

    private final AuditEntryJpaRepository jpa;

    public AuditRepositoryAdapter(AuditEntryJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void save(AuditEntry entry) {
        jpa.save(new AuditEntryEntity(entry.id(), entry.actorId(), entry.action(),
                entry.targetType(), entry.targetId(), entry.detail(), entry.occurredAt()));
    }

    @Override
    public PageResult<AuditEntry> findPage(UUID actorId, String action, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        var result = jpa.findFiltered(actorId, action,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "occurredAt")));
        List<AuditEntry> items = result.getContent().stream()
                .map(e -> new AuditEntry(e.getId(), e.getActorId(), e.getAction(),
                        e.getTargetType(), e.getTargetId(), e.getDetail(), e.getOccurredAt()))
                .toList();
        return new PageResult<>(items, result.getTotalElements(), safePage, safeSize);
    }
}

package br.org.educacao.identity.audit.application.usecase;

import br.org.educacao.identity.audit.application.port.out.AuditRepository;
import br.org.educacao.identity.audit.domain.model.AuditEntry;
import br.org.educacao.identity.shared.application.port.out.AuditPort;
import org.springframework.stereotype.Service;

@Service
public class AuditService implements AuditPort {

    private final AuditRepository auditRepository;

    public AuditService(AuditRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    @Override
    public void record(AuditEntry entry) {
        auditRepository.save(entry);
    }
}

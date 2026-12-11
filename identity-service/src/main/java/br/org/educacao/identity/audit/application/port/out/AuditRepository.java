package br.org.educacao.identity.audit.application.port.out;

import br.org.educacao.identity.audit.domain.model.AuditEntry;
import br.org.educacao.identity.shared.application.port.out.PageResult;
import java.util.UUID;

public interface AuditRepository {

    void save(AuditEntry entry);

    PageResult<AuditEntry> findPage(UUID actorId, String action, int page, int size);
}

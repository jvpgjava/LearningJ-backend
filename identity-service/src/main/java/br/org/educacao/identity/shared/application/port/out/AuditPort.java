package br.org.educacao.identity.shared.application.port.out;

import br.org.educacao.identity.audit.domain.model.AuditEntry;

public interface AuditPort {

    void record(AuditEntry entry);
}

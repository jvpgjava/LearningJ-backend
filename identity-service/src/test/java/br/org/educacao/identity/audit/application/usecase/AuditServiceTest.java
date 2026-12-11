package br.org.educacao.identity.audit.application.usecase;

import static org.mockito.Mockito.verify;

import br.org.educacao.identity.audit.application.port.out.AuditRepository;
import br.org.educacao.identity.audit.domain.model.AuditEntry;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    AuditRepository auditRepository;

    @InjectMocks
    AuditService service;

    @Test
    void recordDelegaAoRepositorio() {
        AuditEntry entry = new AuditEntry(UUID.randomUUID(), UUID.randomUUID(), "grant.create",
                "grant", UUID.randomUUID(), "role=TEACHER", Instant.now());

        service.record(entry);

        verify(auditRepository).save(entry);
    }
}

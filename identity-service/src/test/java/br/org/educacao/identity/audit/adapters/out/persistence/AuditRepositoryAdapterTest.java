package br.org.educacao.identity.audit.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.audit.adapters.out.persistence.entity.AuditEntryEntity;
import br.org.educacao.identity.audit.adapters.out.persistence.repository.AuditEntryJpaRepository;
import br.org.educacao.identity.audit.domain.model.AuditEntry;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class AuditRepositoryAdapterTest {

    @Mock
    AuditEntryJpaRepository jpa;

    @InjectMocks
    AuditRepositoryAdapter adapter;

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    private AuditEntry entry() {
        return new AuditEntry(UUID.randomUUID(), UUID.randomUUID(), "grant.create",
                "grant", UUID.randomUUID(), "role=TEACHER", NOW);
    }

    private AuditEntryEntity entity(AuditEntry e) {
        return new AuditEntryEntity(e.id(), e.actorId(), e.action(), e.targetType(),
                e.targetId(), e.detail(), e.occurredAt());
    }

    @Test
    void savePersisteEntidade() {
        AuditEntry e = entry();

        adapter.save(e);

        ArgumentCaptor<AuditEntryEntity> captor = ArgumentCaptor.forClass(AuditEntryEntity.class);
        verify(jpa).save(captor.capture());
        assertEquals(e.id(), captor.getValue().getId());
        assertEquals("grant.create", captor.getValue().getAction());
    }

    @Test
    void findPageRetornaPaginaMapeada() {
        AuditEntry e = entry();
        when(jpa.findFiltered(any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(entity(e)), PageRequest.of(0, 20), 1));

        var page = adapter.findPage(e.actorId(), "grant.create", 0, 20);

        assertEquals(1, page.items().size());
        assertEquals(1, page.total());
        assertEquals("grant.create", page.items().get(0).action());
    }

    @Test
    void findPageLimitaTamanhoEPagina() {
        when(jpa.findFiltered(any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 1), 0));

        var page = adapter.findPage(null, null, -3, 500);

        assertEquals(0, page.page());
        assertEquals(100, page.size());
        verify(jpa).findFiltered(any(), any(), any());
    }
}

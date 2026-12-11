package br.org.educacao.identity.creator.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.creator.adapters.out.persistence.entity.CreatorApplicationEntity;
import br.org.educacao.identity.creator.adapters.out.persistence.repository.CreatorApplicationJpaRepository;
import br.org.educacao.identity.creator.domain.model.ApplicationStatus;
import br.org.educacao.identity.creator.domain.model.CreatorApplication;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CreatorApplicationRepositoryAdapterTest {

    @Mock
    CreatorApplicationJpaRepository jpa;

    @InjectMocks
    CreatorApplicationRepositoryAdapter adapter;

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();

    private CreatorApplication application() {
        return new CreatorApplication(UUID.randomUUID(), USER_ID, "TEACHER", "Quero ensinar",
                ScopeType.GLOBAL, null, ApplicationStatus.PENDING, null, null, NOW);
    }

    private CreatorApplicationEntity entity(CreatorApplication a) {
        return new CreatorApplicationEntity(a.id(), a.userId(), a.requestedRole(),
                a.justification(), a.scopeType(), a.scopeId(), a.status(), a.decidedBy(),
                a.decidedAt(), a.createdAt());
    }

    @Test
    void findByIdRetornaPedido() {
        CreatorApplication a = application();
        when(jpa.findById(a.id())).thenReturn(Optional.of(entity(a)));

        var result = adapter.findById(a.id());

        assertTrue(result.isPresent());
        assertEquals("TEACHER", result.get().requestedRole());
    }

    @Test
    void findPendingByUserAndRole() {
        CreatorApplication a = application();
        when(jpa.findByUserIdAndRequestedRoleAndStatus(USER_ID, "TEACHER", ApplicationStatus.PENDING))
                .thenReturn(Optional.of(entity(a)));

        assertTrue(adapter.findPendingByUserAndRole(USER_ID, "TEACHER").isPresent());
    }

    @Test
    void findPendingLimitaPagina() {
        when(jpa.findByStatusOrderByCreatedAtAsc(any(), any()))
                .thenReturn(List.of(entity(application())));

        var result = adapter.findPending(-1, 500);

        assertEquals(1, result.size());
        verify(jpa).findByStatusOrderByCreatedAtAsc(any(), any());
    }

    @Test
    void findByUserIdRetornaLista() {
        when(jpa.findByUserIdOrderByCreatedAtDesc(USER_ID))
                .thenReturn(List.of(entity(application())));

        assertEquals(1, adapter.findByUserId(USER_ID).size());
    }

    @Test
    void saveNovoCriaEntidade() {
        CreatorApplication a = application();
        when(jpa.findById(a.id())).thenReturn(Optional.empty());
        when(jpa.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CreatorApplication saved = adapter.save(a);

        assertEquals(ApplicationStatus.PENDING, saved.status());
    }

    @Test
    void saveExistenteAtualizaDecisao() {
        CreatorApplication a = application();
        CreatorApplication decided = a.decide(ApplicationStatus.APPROVED, UUID.randomUUID(), NOW);
        when(jpa.findById(a.id())).thenReturn(Optional.of(entity(a)));
        when(jpa.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CreatorApplication saved = adapter.save(decided);

        assertEquals(ApplicationStatus.APPROVED, saved.status());
        assertEquals(decided.decidedBy(), saved.decidedBy());
    }
}

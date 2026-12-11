package br.org.educacao.identity.creator.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.creator.application.port.out.CreatorApplicationRepository;
import br.org.educacao.identity.creator.domain.model.ApplicationStatus;
import br.org.educacao.identity.creator.domain.model.CreatorApplication;
import br.org.educacao.identity.shared.domain.exception.ConflictException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SubmitCreatorApplicationServiceTest {

    @Mock
    CreatorApplicationRepository applications;

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private SubmitCreatorApplicationService service;

    @BeforeEach
    void setUp() {
        service = new SubmitCreatorApplicationService(applications, CLOCK);
    }

    @Test
    void submitCriaPedidoPendente() {
        UUID userId = UUID.randomUUID();
        when(applications.findPendingByUserAndRole(userId, "TEACHER"))
                .thenReturn(Optional.empty());
        when(applications.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CreatorApplication created = service.submit(userId, "TEACHER", "Quero ensinar",
                ScopeType.GLOBAL, null);

        assertEquals(ApplicationStatus.PENDING, created.status());
        assertEquals("TEACHER", created.requestedRole());
        assertEquals(NOW, created.createdAt());
    }

    @Test
    void submitComPendenteExistenteLancaConflict() {
        UUID userId = UUID.randomUUID();
        CreatorApplication pending = new CreatorApplication(UUID.randomUUID(), userId, "TEACHER",
                "Quero ensinar", ScopeType.GLOBAL, null, ApplicationStatus.PENDING, null, null,
                NOW);
        when(applications.findPendingByUserAndRole(userId, "TEACHER"))
                .thenReturn(Optional.of(pending));

        assertThrows(ConflictException.class, () -> service.submit(userId, "TEACHER",
                "Quero ensinar", ScopeType.GLOBAL, null));
    }
}

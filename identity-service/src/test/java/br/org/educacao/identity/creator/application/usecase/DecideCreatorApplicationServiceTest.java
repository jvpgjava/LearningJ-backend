package br.org.educacao.identity.creator.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.access.application.port.in.SystemGrantUseCase;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.creator.application.port.out.CreatorApplicationRepository;
import br.org.educacao.identity.creator.domain.model.ApplicationStatus;
import br.org.educacao.identity.creator.domain.model.CreatorApplication;
import br.org.educacao.identity.shared.application.port.out.AuditPort;
import br.org.educacao.identity.shared.domain.exception.ForbiddenException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DecideCreatorApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final UUID USER = UUID.randomUUID();
    private static final UUID REVIEWER = UUID.randomUUID();
    private static final UUID APP_ID = UUID.randomUUID();

    @Mock
    CreatorApplicationRepository applications;

    @Mock
    SystemGrantUseCase systemGrant;

    @Mock
    AuthorizationService authorization;

    @Mock
    AuditPort audit;

    private CreatorApplication pending() {
        return new CreatorApplication(APP_ID, USER, "TEACHER", "Quero ensinar",
                ScopeType.GLOBAL, null, ApplicationStatus.PENDING, null, null, NOW);
    }

    private DecideCreatorApplicationService service() {
        return new DecideCreatorApplicationService(applications, systemGrant, authorization, audit, CLOCK);
    }

    @Test
    void aprovacaoConcedePapelAoSolicitante() {
        when(applications.findById(APP_ID)).thenReturn(Optional.of(pending()));
        when(applications.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CreatorApplication decided = service().decide(REVIEWER, APP_ID, ApplicationStatus.APPROVED);

        assertEquals(ApplicationStatus.APPROVED, decided.status());
        verify(systemGrant).grant(eq(REVIEWER), eq(USER), eq("TEACHER"),
                eq(ScopeType.GLOBAL), eq(null), any(), eq(null));
        verify(audit).record(any());
    }

    @Test
    void rejeicaoNaoConcedePapel() {
        when(applications.findById(APP_ID)).thenReturn(Optional.of(pending()));
        when(applications.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CreatorApplication decided = service().decide(REVIEWER, APP_ID, ApplicationStatus.REJECTED);

        assertEquals(ApplicationStatus.REJECTED, decided.status());
        verify(systemGrant, never()).grant(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void autoaprovacaoProibida() {
        when(applications.findById(APP_ID)).thenReturn(Optional.of(pending()));
        assertThrows(ForbiddenException.class,
                () -> service().decide(USER, APP_ID, ApplicationStatus.APPROVED));
        verify(systemGrant, never()).grant(any(), any(), any(), any(), any(), any(), any());
    }
}

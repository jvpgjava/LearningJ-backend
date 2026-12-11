package br.org.educacao.identity.creator.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.shared.domain.exception.ConflictException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CreatorApplicationTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final UUID USER = UUID.randomUUID();
    private static final UUID REVIEWER = UUID.randomUUID();

    private CreatorApplication pending() {
        return new CreatorApplication(UUID.randomUUID(), USER, "TEACHER",
                "Quero ensinar Java", ScopeType.GLOBAL, null, ApplicationStatus.PENDING,
                null, null, NOW);
    }

    @Test
    void aprovacaoConcedeDecisao() {
        CreatorApplication decided = pending().decide(ApplicationStatus.APPROVED, REVIEWER, NOW);
        assertEquals(ApplicationStatus.APPROVED, decided.status());
        assertEquals(REVIEWER, decided.decidedBy());
    }

    @Test
    void autoaprovacaoProibida() {
        assertThrows(IllegalArgumentException.class,
                () -> pending().decide(ApplicationStatus.APPROVED, USER, NOW));
    }

    @Test
    void segundaDecisaoNegada() {
        CreatorApplication decided = pending().decide(ApplicationStatus.REJECTED, REVIEWER, NOW);
        assertThrows(ConflictException.class,
                () -> decided.decide(ApplicationStatus.APPROVED, REVIEWER, NOW));
    }

    @Test
    void papelDeCriadorInvalidoRejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new CreatorApplication(UUID.randomUUID(), USER, "ADMIN", "x",
                        ScopeType.GLOBAL, null, ApplicationStatus.PENDING, null, null, NOW));
    }

    @Test
    void justificativaObrigatoria() {
        assertThrows(IllegalArgumentException.class, () ->
                new CreatorApplication(UUID.randomUUID(), USER, "TEACHER", " ",
                        ScopeType.GLOBAL, null, ApplicationStatus.PENDING, null, null, NOW));
    }
}

package br.org.educacao.education.authoring.domain.model;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReviewTest {

    @Test
    void rejeicaoSemParecerERejeitada() {
        assertThrows(IllegalArgumentException.class, () -> new Review(UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), ReviewDecision.REJECT, null,
                Instant.now()));
        assertThrows(IllegalArgumentException.class, () -> new Review(UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), ReviewDecision.REJECT, "  ",
                Instant.now()));
    }

    @Test
    void aprovacaoSemComentarioEAceita() {
        new Review(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                ReviewDecision.APPROVE, null, Instant.now());
    }
}

package br.org.educacao.gateway.admission;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class InMemoryRateLimitStoreTest {

    @Test
    void limiteRespeitadoDentroDaJanela() {
        InMemoryRateLimitStore store = new InMemoryRateLimitStore();
        Duration window = Duration.ofSeconds(60);
        assertTrue(store.tryConsume("k", 2, window).block());
        assertTrue(store.tryConsume("k", 2, window).block());
        assertFalse(store.tryConsume("k", 2, window).block());
        assertTrue(store.tryConsume("outra-chave", 2, window).block());
    }

    @Test
    void janelaExpiradaReiniciaContagem() throws Exception {
        InMemoryRateLimitStore store = new InMemoryRateLimitStore();
        Duration window = Duration.ofMillis(100);
        assertTrue(store.tryConsume("k", 1, window).block());
        assertFalse(store.tryConsume("k", 1, window).block());
        Thread.sleep(150);
        assertTrue(store.tryConsume("k", 1, window).block());
    }
}

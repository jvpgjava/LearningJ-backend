package br.org.educacao.identity.audit.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuditEntryTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    @Test
    void entradaValida() {
        AuditEntry entry = new AuditEntry(UUID.randomUUID(), UUID.randomUUID(), "grant.create",
                "grant", UUID.randomUUID(), "role=TEACHER", NOW);

        assertEquals("grant.create", entry.action());
    }

    @Test
    void actionInvalidaLancaExcecao() {
        assertThrows(IllegalArgumentException.class, () -> new AuditEntry(UUID.randomUUID(),
                UUID.randomUUID(), null, "grant", UUID.randomUUID(), "d", NOW));
        assertThrows(IllegalArgumentException.class, () -> new AuditEntry(UUID.randomUUID(),
                UUID.randomUUID(), "  ", "grant", UUID.randomUUID(), "d", NOW));
        assertThrows(IllegalArgumentException.class, () -> new AuditEntry(UUID.randomUUID(),
                UUID.randomUUID(), "x".repeat(129), "grant", UUID.randomUUID(), "d", NOW));
    }

    @Test
    void targetTypeInvalidoLancaExcecao() {
        assertThrows(IllegalArgumentException.class, () -> new AuditEntry(UUID.randomUUID(),
                UUID.randomUUID(), "a", null, UUID.randomUUID(), "d", NOW));
        assertThrows(IllegalArgumentException.class, () -> new AuditEntry(UUID.randomUUID(),
                UUID.randomUUID(), "a", "x".repeat(129), UUID.randomUUID(), "d", NOW));
    }

    @Test
    void detailInvalidoLancaExcecao() {
        assertThrows(NullPointerException.class, () -> new AuditEntry(UUID.randomUUID(),
                UUID.randomUUID(), "a", "grant", UUID.randomUUID(), null, NOW));
        assertThrows(IllegalArgumentException.class, () -> new AuditEntry(UUID.randomUUID(),
                UUID.randomUUID(), "a", "grant", UUID.randomUUID(), "x".repeat(1025), NOW));
    }

    @Test
    void occurredAtObrigatorio() {
        assertThrows(NullPointerException.class, () -> new AuditEntry(UUID.randomUUID(),
                UUID.randomUUID(), "a", "grant", UUID.randomUUID(), "d", null));
    }
}

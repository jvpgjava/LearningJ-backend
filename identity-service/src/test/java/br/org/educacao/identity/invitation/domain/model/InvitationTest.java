package br.org.educacao.identity.invitation.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.identity.shared.domain.exception.ConflictException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InvitationTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    private Invitation invitation(Instant expiresAt) {
        return new Invitation(UUID.randomUUID(), UUID.randomUUID(), "TEACHER",
                Invitation.hashToken("token-secreto"), expiresAt, null, null, UUID.randomUUID());
    }

    @Test
    void hashDeterministicoENaoExpoeToken() {
        String hash = Invitation.hashToken("token-secreto");
        assertEquals(64, hash.length());
        assertNotEquals("token-secreto", hash);
        assertEquals(hash, Invitation.hashToken("token-secreto"));
        assertTrue(Invitation.matchesToken("token-secreto", hash));
        assertFalse(Invitation.matchesToken("outro-token", hash));
    }

    @Test
    void conviteValidoPodeSerAceitoUmaVez() {
        Invitation accepted = invitation(NOW.plusSeconds(3600)).accept(NOW);
        assertThrows(ConflictException.class, () -> accepted.accept(NOW));
    }

    @Test
    void conviteExpiradoNaoPodeSerAceito() {
        assertThrows(ConflictException.class,
                () -> invitation(NOW.minusSeconds(1)).accept(NOW));
    }

    @Test
    void conviteRevogadoNaoPodeSerAceito() {
        Invitation revoked = invitation(NOW.plusSeconds(3600)).revoke(NOW);
        assertThrows(ConflictException.class, () -> revoked.accept(NOW));
    }

    @Test
    void tokenHashInvalidoERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new Invitation(UUID.randomUUID(), UUID.randomUUID(), "TEACHER", "curto",
                        NOW.plusSeconds(60), null, null, UUID.randomUUID()));
    }
}

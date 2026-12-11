package br.org.educacao.education.certificate.domain.model;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CertificateDomainTest {

    @Test
    void certificadoAtivoEValidoERevogadoNao() {
        var active = new Certificate(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), "ABCDEFGHJKLM", CertificateStatus.ACTIVE, false,
                Instant.now(), null);
        assertTrue(active.isValid());
        var revoked = new Certificate(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), "ABCDEFGHJKLM", CertificateStatus.REVOKED, false,
                Instant.now(), Instant.now());
        assertFalse(revoked.isValid());
        assertThrows(IllegalArgumentException.class,
                () -> new Certificate(UUID.randomUUID(), UUID.randomUUID(),
                        UUID.randomUUID(), "", CertificateStatus.ACTIVE, false, Instant.now(),
                        null));
    }
}

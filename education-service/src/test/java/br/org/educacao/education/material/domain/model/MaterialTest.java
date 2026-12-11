package br.org.educacao.education.material.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class MaterialTest {

    @Test
    void pathTraversalNoNomeESanitizadoParaBase() {
        assertEquals("passwd", Material.sanitizeFileName("../../etc/passwd"));
        assertEquals("aula.pdf", Material.sanitizeFileName("pasta/aula.pdf"));
        assertThrows(IllegalArgumentException.class, () -> Material.sanitizeFileName(".."));
        assertThrows(IllegalArgumentException.class, () -> Material.sanitizeFileName(""));
    }

    @Test
    void caminhoComDiretorioExtraiBase() {
        assertEquals("aula.pdf", Material.sanitizeFileName("pasta/aula.pdf"));
        assertEquals("aula.pdf", Material.sanitizeFileName("C:\\temp\\aula.pdf"));
    }

    @Test
    void checksumInvalidoERejeitado() {
        assertThrows(IllegalArgumentException.class, () -> new Material(
                java.util.UUID.randomUUID(), java.util.UUID.randomUUID(),
                java.util.UUID.randomUUID(), "a.pdf", "k", "xyz", 10, "application/pdf",
                null, false, MaterialStatus.PENDING_UPLOAD, java.time.Instant.now()));
    }

    @Test
    void tamanhoAcimaDoLimiteERejeitado() {
        assertThrows(IllegalArgumentException.class, () -> new Material(
                java.util.UUID.randomUUID(), java.util.UUID.randomUUID(),
                java.util.UUID.randomUUID(), "a.pdf", "k", "a".repeat(64),
                Material.MAX_SIZE_BYTES + 1, "application/pdf", null, false,
                MaterialStatus.PENDING_UPLOAD, java.time.Instant.now()));
    }
}

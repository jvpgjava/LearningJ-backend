package br.org.educacao.education.material.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MaterialExtraTest {

    private Material material(String fileName, String storageKey, String checksum,
                              long sizeBytes, String mimeType, String license) {
        return new Material(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), fileName,
                storageKey, checksum, sizeBytes, mimeType, license, false,
                MaterialStatus.PENDING_UPLOAD, Instant.now());
    }

    @Test
    void nomeDeArquivoInvalidoERejeitado() {
        assertThrows(IllegalArgumentException.class,
                () -> material(null, "k", "a".repeat(64), 10, "application/pdf", null));
        assertThrows(IllegalArgumentException.class,
                () -> material("  ", "k", "a".repeat(64), 10, "application/pdf", null));
        assertThrows(IllegalArgumentException.class,
                () -> material("a".repeat(256), "k", "a".repeat(64), 10, "application/pdf",
                        null));
        assertThrows(IllegalArgumentException.class,
                () -> material("a/b.pdf", "k", "a".repeat(64), 10, "application/pdf", null));
        assertThrows(IllegalArgumentException.class,
                () -> material("a\\b.pdf", "k", "a".repeat(64), 10, "application/pdf", null));
        assertThrows(IllegalArgumentException.class,
                () -> material("a..pdf", "k", "a".repeat(64), 10, "application/pdf", null));
    }

    @Test
    void storageKeyInvalidoERejeitado() {
        assertThrows(IllegalArgumentException.class,
                () -> material("a.pdf", null, "a".repeat(64), 10, "application/pdf", null));
        assertThrows(IllegalArgumentException.class,
                () -> material("a.pdf", " ", "a".repeat(64), 10, "application/pdf", null));
        assertThrows(IllegalArgumentException.class,
                () -> material("a.pdf", "a".repeat(501), "a".repeat(64), 10,
                        "application/pdf", null));
        assertThrows(IllegalArgumentException.class,
                () -> material("a.pdf", "a/../b", "a".repeat(64), 10, "application/pdf",
                        null));
    }

    @Test
    void checksumNuloAceitoMimeELicencaValidados() {
        Material ok = material("a.pdf", "k", null, 10, "application/pdf", null);
        assertEquals("a.pdf", ok.fileName());
        assertThrows(IllegalArgumentException.class,
                () -> material("a.pdf", "k", null, 0, "application/pdf", null));
        assertThrows(IllegalArgumentException.class,
                () -> material("a.pdf", "k", null, 10, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> material("a.pdf", "k", null, 10, "sem-barra", null));
        assertThrows(IllegalArgumentException.class,
                () -> material("a.pdf", "k", null, 10, "application/pdf",
                        "x".repeat(201)));
    }

    @Test
    void sanitizarNomeRejeitaNuloBrancoEPonto() {
        assertThrows(IllegalArgumentException.class, () -> Material.sanitizeFileName(null));
        assertThrows(IllegalArgumentException.class, () -> Material.sanitizeFileName("   "));
        assertThrows(IllegalArgumentException.class, () -> Material.sanitizeFileName("."));
        assertEquals("b.pdf", Material.sanitizeFileName("a/../b.pdf"));
        assertEquals("aula.pdf", Material.sanitizeFileName("  aula.pdf  "));
    }
}

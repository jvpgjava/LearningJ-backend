package br.org.educacao.education.certificate.adapters.out.pdf;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.education.certificate.domain.model.Certificate;
import br.org.educacao.education.certificate.domain.model.CertificateStatus;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OpenPdfCertificateRendererTest {

    @Test
    void geraPdfRealComQr() throws Exception {
        var renderer = new OpenPdfCertificateRenderer();
        Certificate certificate = new Certificate(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), "ABCDEFGHJKLM", CertificateStatus.ACTIVE, false,
                Instant.parse("2026-12-11T10:00:00Z"), null);
        byte[] pdf = renderer.render(certificate, "Java Básico",
                "http://localhost:8080/api/v1/certificates/verify/ABCDEFGHJKLM");
        assertTrue(pdf.length > 500);
        assertTrue(new String(pdf, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF"));
        assertNotNull(OpenPdfCertificateRenderer.toQrImage(
                "http://localhost:8080/api/v1/certificates/verify/ABCDEFGHJKLM"));
    }
}

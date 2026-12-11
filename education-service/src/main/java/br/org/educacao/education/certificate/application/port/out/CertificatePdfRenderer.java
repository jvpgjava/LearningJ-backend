package br.org.educacao.education.certificate.application.port.out;

import br.org.educacao.education.certificate.domain.model.Certificate;

/** Gera o PDF do certificado (com QR de verificação) no servidor. */
public interface CertificatePdfRenderer {

    byte[] render(Certificate certificate, String courseTitle, String verificationUrl);
}

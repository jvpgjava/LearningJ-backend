package br.org.educacao.education.certificate.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Um certificado por aluno/curso (UNIQUE user_id, course_id). */
public record Certificate(UUID id, UUID userId, UUID courseId, String code,
                          CertificateStatus status, boolean shared, Instant issuedAt,
                          Instant revokedAt) {

    public Certificate {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("código de verificação ausente");
        }
    }

    public boolean isValid() {
        return status == CertificateStatus.ACTIVE;
    }
}

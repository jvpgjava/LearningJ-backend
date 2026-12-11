package br.org.educacao.education.adapters.in.web.v1.dto.response;

import br.org.educacao.education.certificate.application.port.in.CertificateUseCase.CertificateView;
import br.org.educacao.education.certificate.application.port.in.CertificateUseCase.VerificationResult;
import java.time.Instant;
import java.util.UUID;

public final class CertificateResponses {

    private CertificateResponses() {
    }

    public record CertificateResponse(UUID id, UUID userId, UUID courseId, String courseTitle,
                                      String courseSlug, String code, String status,
                                      boolean shared, Instant issuedAt, Instant revokedAt) {

        public static CertificateResponse from(CertificateView view) {
            var certificate = view.certificate();
            return new CertificateResponse(certificate.id(), certificate.userId(),
                    certificate.courseId(), view.courseTitle(), view.courseSlug(),
                    certificate.code(), certificate.status().name(), certificate.shared(),
                    certificate.issuedAt(), certificate.revokedAt());
        }
    }

    public record VerificationResponse(String code, boolean valid, String status,
                                       String courseTitle, Instant issuedAt, boolean shared) {

        public static VerificationResponse from(VerificationResult result) {
            return new VerificationResponse(result.code(), result.valid(), result.status(),
                    result.courseTitle(), result.issuedAt(), result.shared());
        }
    }
}

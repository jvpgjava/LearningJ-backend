package br.org.educacao.education.certificate.application.port.in;

import br.org.educacao.education.certificate.domain.model.Certificate;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CertificateUseCase {

    record CertificateView(Certificate certificate, String courseTitle, String courseSlug) {
    }

    record VerificationResult(String code, boolean valid, String status, String courseTitle,
                              Instant issuedAt, boolean shared) {
    }

    /** Emite se elegível; vazio quando o aluno ainda não concluiu/aprovou. */
    Optional<CertificateView> issueForCompletion(UUID userId, UUID courseId, Instant completedAt);

    List<CertificateView> listMyCertificates(UUID actorId);

    CertificateView getMyCertificate(UUID actorId, UUID certificateId);

    byte[] downloadMyCertificate(UUID actorId, UUID certificateId);

    CertificateView setShared(UUID actorId, UUID certificateId, boolean shared);

    CertificateView revokeCertificate(UUID actorId, UUID certificateId, String reason);

    VerificationResult verifyByCode(String code);
}

package br.org.educacao.education.certificate.application.port.out;

import br.org.educacao.education.certificate.domain.model.Certificate;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CertificateStore {

    /** Insere se não existir certificado para (userId, courseId); devolve o existente. */
    Certificate insertIfAbsent(Certificate certificate);

    Optional<Certificate> findById(UUID certificateId);

    Optional<Certificate> findByUserAndCourse(UUID userId, UUID courseId);

    Optional<Certificate> findByCode(String code);

    List<Certificate> listByUser(UUID userId);

    void updateShared(UUID certificateId, boolean shared);

    void revoke(UUID certificateId, UUID revokedBy, String reason, Instant revokedAt);
}

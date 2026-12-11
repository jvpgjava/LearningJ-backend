package br.org.educacao.education.certificate.application.usecase;

import br.org.educacao.education.assessment.application.port.out.AssessmentStore;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.certificate.application.port.in.CertificateUseCase;
import br.org.educacao.education.certificate.application.port.out.CertificatePdfRenderer;
import br.org.educacao.education.certificate.application.port.out.CertificateStore;
import br.org.educacao.education.certificate.domain.model.Certificate;
import br.org.educacao.education.certificate.domain.model.CertificateStatus;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CertificateService implements CertificateUseCase {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 12;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final CertificateStore store;
    private final CatalogStore catalog;
    private final LearningStore learning;
    private final AssessmentStore assessment;
    private final CourseAccess access;
    private final CertificatePdfRenderer pdfRenderer;
    private final String publicBaseUrl;

    public CertificateService(CertificateStore store, CatalogStore catalog,
                              LearningStore learning, AssessmentStore assessment,
                              CourseAccess access, CertificatePdfRenderer pdfRenderer,
                              @Value("${education.public-base-url:http://localhost:8080}")
                              String publicBaseUrl) {
        this.store = store;
        this.catalog = catalog;
        this.learning = learning;
        this.assessment = assessment;
        this.access = access;
        this.pdfRenderer = pdfRenderer;
        this.publicBaseUrl = publicBaseUrl;
    }

    /**
     * Regra de emissão: matrícula concluída e, havendo quizzes no curso,
     * todos com ao menos uma tentativa aprovada. Conclusão duplicada
     * retorna o certificado já emitido (um por aluno/curso).
     */
    @Override
    @Transactional
    public Optional<CertificateView> issueForCompletion(UUID userId, UUID courseId,
                                                        Instant completedAt) {
        boolean completed = learning.findEnrollment(userId, courseId)
                .map(e -> e.isCompleted()).orElse(false);
        if (!completed) {
            return Optional.empty();
        }
        List<UUID> quizIds = assessment.listQuizzesByCourse(courseId).stream()
                .map(q -> q.id()).toList();
        if (!quizIds.isEmpty()) {
            long passed = assessment.listPassedAttemptsByUserAndCourse(userId, courseId)
                    .stream().map(a -> a.quizId()).distinct().count();
            if (passed < quizIds.size()) {
                return Optional.empty();
            }
        }
        Course course = catalog.findCourseById(courseId)
                .orElseThrow(() -> new NotFoundException("curso não encontrado"));
        Certificate certificate = new Certificate(UUID.randomUUID(), userId, courseId,
                generateCode(), CertificateStatus.ACTIVE, false, Instant.now(), null);
        Certificate saved = store.insertIfAbsent(certificate);
        return Optional.of(new CertificateView(saved, course.title(), course.slug()));
    }

    @Override
    public List<CertificateView> listMyCertificates(UUID actorId) {
        return store.listByUser(actorId).stream().map(this::viewOf).toList();
    }

    @Override
    public CertificateView getMyCertificate(UUID actorId, UUID certificateId) {
        Certificate certificate = requireOwn(actorId, certificateId);
        return viewOf(certificate);
    }

    @Override
    public byte[] downloadMyCertificate(UUID actorId, UUID certificateId) {
        CertificateView view = getMyCertificate(actorId, certificateId);
        return pdfRenderer.render(view.certificate(), view.courseTitle(),
                verificationUrl(view.certificate().code()));
    }

    @Override
    @Transactional
    public CertificateView setShared(UUID actorId, UUID certificateId, boolean shared) {
        Certificate certificate = requireOwn(actorId, certificateId);
        store.updateShared(certificateId, shared);
        Certificate updated = new Certificate(certificate.id(), certificate.userId(),
                certificate.courseId(), certificate.code(), certificate.status(), shared,
                certificate.issuedAt(), certificate.revokedAt());
        return viewOf(updated);
    }

    @Override
    @Transactional
    public CertificateView revokeCertificate(UUID actorId, UUID certificateId, String reason) {
        Certificate certificate = store.findById(certificateId)
                .orElseThrow(() -> new NotFoundException("certificado não encontrado"));
        Course course = access.requireCourse(certificate.courseId());
        access.requireEdit(actorId, course);
        if (certificate.status() == CertificateStatus.REVOKED) {
            throw new ConflictException("certificado já revogado");
        }
        store.revoke(certificateId, actorId, reason, Instant.now());
        Certificate revoked = new Certificate(certificate.id(), certificate.userId(),
                certificate.courseId(), certificate.code(), CertificateStatus.REVOKED,
                certificate.shared(), certificate.issuedAt(), Instant.now());
        return viewOf(revoked);
    }

    @Override
    public VerificationResult verifyByCode(String code) {
        Optional<Certificate> found = store.findByCode(code);
        if (found.isEmpty()) {
            return new VerificationResult(code, false, "NOT_FOUND", null, null, false);
        }
        Certificate certificate = found.get();
        Course course = catalog.findCourseById(certificate.courseId()).orElse(null);
        boolean valid = certificate.isValid();
        return new VerificationResult(code, valid, certificate.status().name(),
                certificate.shared() && course != null ? course.title() : null,
                certificate.issuedAt(), certificate.shared());
    }

    private Certificate requireOwn(UUID actorId, UUID certificateId) {
        Certificate certificate = store.findById(certificateId)
                .orElseThrow(() -> new NotFoundException("certificado não encontrado"));
        if (!certificate.userId().equals(actorId)) {
            throw new NotFoundException("certificado não encontrado");
        }
        return certificate;
    }

    private CertificateView viewOf(Certificate certificate) {
        Course course = catalog.findCourseById(certificate.courseId()).orElse(null);
        return new CertificateView(certificate,
                course == null ? null : course.title(),
                course == null ? null : course.slug());
    }

    private String verificationUrl(String code) {
        String base = publicBaseUrl.endsWith("/")
                ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1) : publicBaseUrl;
        return base + "/api/v1/certificates/verify/" + code;
    }

    static String generateCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        }
        return code.toString();
    }
}

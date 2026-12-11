package br.org.educacao.education.certificate.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.education.assessment.application.port.out.AssessmentStore;
import br.org.educacao.education.assessment.domain.model.Attempt;
import br.org.educacao.education.assessment.domain.model.AttemptStatus;
import br.org.educacao.education.assessment.domain.model.Quiz;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.certificate.application.port.out.CertificatePdfRenderer;
import br.org.educacao.education.certificate.application.port.out.CertificateStore;
import br.org.educacao.education.certificate.domain.model.Certificate;
import br.org.educacao.education.certificate.domain.model.CertificateStatus;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CertificateServiceExtraTest {

    @Mock
    CertificateStore store;

    @Mock
    CatalogStore catalog;

    @Mock
    LearningStore learning;

    @Mock
    AssessmentStore assessment;

    @Mock
    CourseAccess access;

    @Mock
    CertificatePdfRenderer pdfRenderer;

    private final UUID actor = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();
    private final UUID certificateId = UUID.randomUUID();

    private CertificateService service() {
        return new CertificateService(store, catalog, learning, assessment, access,
                pdfRenderer, "https://learningj.exemplo/");
    }

    private Course course() {
        return new Course(courseId, "java-basico", "Java", CourseStatus.PUBLISHED);
    }

    private Certificate certificate(boolean shared, CertificateStatus status) {
        return new Certificate(certificateId, actor, courseId, "ABCDEFGHJKLM", status,
                shared, Instant.now(), status == CertificateStatus.REVOKED ? Instant.now()
                        : null);
    }

    @Test
    void emiteQuandoTodosQuizzesAprovados() {
        UUID quizId = UUID.randomUUID();
        UUID quiz2 = UUID.randomUUID();
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(
                new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE, Instant.now(),
                        Instant.now())));
        when(assessment.listQuizzesByCourse(courseId)).thenReturn(List.of(
                new Quiz(quizId, courseId, "Q1", null, 60.0, null, null,
                        br.org.educacao.education.assessment.domain.model.FeedbackPolicy.SCORE_ONLY,
                        br.org.educacao.education.assessment.domain.model.QuizStatus.PUBLISHED,
                        actor, Instant.now()),
                new Quiz(quiz2, courseId, "Q2", null, 60.0, null, null,
                        br.org.educacao.education.assessment.domain.model.FeedbackPolicy.SCORE_ONLY,
                        br.org.educacao.education.assessment.domain.model.QuizStatus.PUBLISHED,
                        actor, Instant.now())));
        when(assessment.listPassedAttemptsByUserAndCourse(actor, courseId)).thenReturn(
                List.of(new Attempt(UUID.randomUUID(), quizId, actor, 1,
                        AttemptStatus.GRADED, List.of(), Map.of(), Instant.now(),
                        Instant.now(), 90.0, true, false),
                        new Attempt(UUID.randomUUID(), quiz2, actor, 1,
                                AttemptStatus.GRADED, List.of(), Map.of(), Instant.now(),
                                Instant.now(), 80.0, true, false)));
        when(catalog.findCourseById(courseId)).thenReturn(Optional.of(course()));
        when(store.insertIfAbsent(any())).thenAnswer(inv -> inv.getArgument(0));
        assertTrue(service().issueForCompletion(actor, courseId, Instant.now()).isPresent());
    }

    @Test
    void listarObterBaixarECompartilhar() {
        when(store.listByUser(actor)).thenReturn(List.of(certificate(false,
                CertificateStatus.ACTIVE)));
        when(catalog.findCourseById(courseId)).thenReturn(Optional.of(course()));
        assertEquals(1, service().listMyCertificates(actor).size());
        when(store.findById(certificateId)).thenReturn(
                Optional.of(certificate(false, CertificateStatus.ACTIVE)));
        var view = service().getMyCertificate(actor, certificateId);
        assertEquals("java-basico", view.courseSlug());
        when(pdfRenderer.render(any(), any(), any())).thenReturn(new byte[]{1, 2, 3});
        byte[] pdf = service().downloadMyCertificate(actor, certificateId);
        assertEquals(3, pdf.length);
        verify(pdfRenderer).render(any(), any(),
                org.mockito.ArgumentMatchers.eq(
                        "https://learningj.exemplo/api/v1/certificates/verify/ABCDEFGHJKLM"));
        var shared = service().setShared(actor, certificateId, true);
        assertTrue(shared.certificate().shared());
        verify(store).updateShared(certificateId, true);
    }

    @Test
    void certificadoDeOutroAlunoDaNotFound() {
        Certificate other = new Certificate(certificateId, UUID.randomUUID(), courseId,
                "ABCDEFGHJKLM", CertificateStatus.ACTIVE, false, Instant.now(), null);
        when(store.findById(certificateId)).thenReturn(Optional.of(other));
        assertThrows(NotFoundException.class,
                () -> service().getMyCertificate(actor, certificateId));
    }

    @Test
    void revogarComSucesso() {
        when(store.findById(certificateId)).thenReturn(
                Optional.of(certificate(false, CertificateStatus.ACTIVE)));
        when(access.requireCourse(courseId)).thenReturn(course());
        when(catalog.findCourseById(courseId)).thenReturn(Optional.of(course()));
        var revoked = service().revokeCertificate(actor, certificateId, "fraude");
        assertEquals(CertificateStatus.REVOKED, revoked.certificate().status());
        verify(store).revoke(any(), any(), any(), any());
    }

    @Test
    void verificacaoCompartilhadaMostraCursoERevogadoEInvalido() {
        when(store.findByCode("ABCDEFGHJKLM")).thenReturn(
                Optional.of(certificate(true, CertificateStatus.ACTIVE)));
        when(catalog.findCourseById(courseId)).thenReturn(Optional.of(course()));
        var result = service().verifyByCode("ABCDEFGHJKLM");
        assertTrue(result.valid());
        assertEquals("Java", result.courseTitle());
        when(store.findByCode("ABCDEFGHJKLM")).thenReturn(
                Optional.of(certificate(true, CertificateStatus.REVOKED)));
        var revoked = service().verifyByCode("ABCDEFGHJKLM");
        assertFalse(revoked.valid());
        assertEquals("REVOKED", revoked.status());
        assertEquals("Java", revoked.courseTitle());
    }
}

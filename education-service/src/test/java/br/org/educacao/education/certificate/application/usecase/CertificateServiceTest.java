package br.org.educacao.education.certificate.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import br.org.educacao.education.assessment.application.port.out.AssessmentStore;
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
import br.org.educacao.education.shared.domain.exception.ConflictException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CertificateServiceTest {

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

    private CertificateService service() {
        return new CertificateService(store, catalog, learning, assessment, access,
                pdfRenderer, "http://localhost:8080");
    }

    private Course course() {
        return new Course(courseId, "java-basico", "Java", CourseStatus.PUBLISHED);
    }

    private void completedEnrollment() {
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(
                new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE, Instant.now(),
                        Instant.now())));
    }

    @Test
    void emiteParaConcluinteSemQuiz() {
        completedEnrollment();
        when(assessment.listQuizzesByCourse(courseId)).thenReturn(List.of());
        when(catalog.findCourseById(courseId)).thenReturn(Optional.of(course()));
        when(store.insertIfAbsent(any())).thenAnswer(inv -> inv.getArgument(0));
        var issued = service().issueForCompletion(actor, courseId, Instant.now());
        assertTrue(issued.isPresent());
        assertEquals("Java", issued.get().courseTitle());
        assertEquals(12, issued.get().certificate().code().length());
    }

    @Test
    void naoEmiteSemConclusao() {
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.empty());
        assertTrue(service().issueForCompletion(actor, courseId, Instant.now()).isEmpty());
    }

    @Test
    void naoEmiteComQuizNaoAprovado() {
        UUID quizId = UUID.randomUUID();
        completedEnrollment();
        when(assessment.listQuizzesByCourse(courseId)).thenReturn(List.of(new Quiz(quizId,
                courseId, "Quiz", null, 60.0, null, null,
                br.org.educacao.education.assessment.domain.model.FeedbackPolicy.SCORE_ONLY,
                br.org.educacao.education.assessment.domain.model.QuizStatus.PUBLISHED,
                actor, Instant.now())));
        when(assessment.listPassedAttemptsByUserAndCourse(actor, courseId))
                .thenReturn(List.of());
        assertTrue(service().issueForCompletion(actor, courseId, Instant.now()).isEmpty());
    }

    @Test
    void conclusaoDuplicadaRetornaExistente() {
        completedEnrollment();
        when(assessment.listQuizzesByCourse(courseId)).thenReturn(List.of());
        when(catalog.findCourseById(courseId)).thenReturn(Optional.of(course()));
        Certificate existing = new Certificate(UUID.randomUUID(), actor, courseId,
                "ABCDEFGHJKLM", CertificateStatus.ACTIVE, false, Instant.now(), null);
        when(store.insertIfAbsent(any())).thenReturn(existing);
        var issued = service().issueForCompletion(actor, courseId, Instant.now());
        assertTrue(issued.isPresent());
        assertEquals("ABCDEFGHJKLM", issued.get().certificate().code());
    }

    @Test
    void verificacaoPublicaNaoExpoeCursoSemCompartilhar() {
        Certificate certificate = new Certificate(UUID.randomUUID(), actor, courseId,
                "ABCDEFGHJKLM", CertificateStatus.ACTIVE, false, Instant.now(), null);
        when(store.findByCode("ABCDEFGHJKLM")).thenReturn(Optional.of(certificate));
        when(catalog.findCourseById(courseId)).thenReturn(Optional.of(course()));
        var result = service().verifyByCode("ABCDEFGHJKLM");
        assertTrue(result.valid());
        assertEquals(null, result.courseTitle());
        assertFalse(result.shared());
    }

    @Test
    void verificacaoDeCodigoInexistenteEInvalida() {
        when(store.findByCode("XXXX")).thenReturn(Optional.empty());
        var result = service().verifyByCode("XXXX");
        assertFalse(result.valid());
        assertEquals("NOT_FOUND", result.status());
    }

    @Test
    void revogarDuasVezesDaConflito() {
        UUID certificateId = UUID.randomUUID();
        Certificate certificate = new Certificate(certificateId, actor, courseId,
                "ABCDEFGHJKLM", CertificateStatus.REVOKED, false, Instant.now(),
                Instant.now());
        when(store.findById(certificateId)).thenReturn(Optional.of(certificate));
        when(access.requireCourse(courseId)).thenReturn(course());
        assertThrows(ConflictException.class,
                () -> service().revokeCertificate(actor, certificateId, "fraude"));
    }

    @Test
    void codigoTemDozeCaracteresSemAmbiguidade() {
        String code = CertificateService.generateCode();
        assertEquals(12, code.length());
        assertFalse(code.contains("0"));
        assertFalse(code.contains("O"));
        assertFalse(code.contains("1"));
        assertFalse(code.contains("I"));
    }
}

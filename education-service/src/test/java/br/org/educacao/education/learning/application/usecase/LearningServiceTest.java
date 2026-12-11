package br.org.educacao.education.learning.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.certificate.application.port.in.CertificateUseCase;
import br.org.educacao.education.catalog.domain.model.Lesson;
import br.org.educacao.education.catalog.domain.model.LessonKind;
import br.org.educacao.education.catalog.domain.model.Module;
import br.org.educacao.education.learning.application.port.in.LearningUseCase.UpdateProgressCommand;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.shared.application.port.out.OutboxPort;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LearningServiceTest {

    @Mock
    LearningStore learning;

    @Mock
    CatalogStore catalog;

    @Mock
    OutboxPort outbox;

    @Mock
    CertificateUseCase certificates;

    private final UUID actor = UUID.randomUUID();

    private LearningService service() {
        return new LearningService(learning, catalog, outbox, certificates);
    }

    @Test
    void matriculaEmCursoArquivadoDaConflito() {
        var service = service();
        UUID courseId = UUID.randomUUID();
        when(catalog.findCourseById(courseId)).thenReturn(Optional.of(
                new Course(courseId, "java-basico", "Java", CourseStatus.ARCHIVED)));
        assertThrows(ConflictException.class, () -> service.enroll(actor, courseId));
    }

    @Test
    void matriculaRepetidaEIdempotente() {
        var service = service();
        UUID courseId = UUID.randomUUID();
        when(catalog.findCourseById(courseId)).thenReturn(Optional.of(
                new Course(courseId, "java-basico", "Java", CourseStatus.PUBLISHED)));
        Enrollment existing = new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE,
                Instant.now(), null);
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(existing));
        assertEquals(existing, service.enroll(actor, courseId));
    }

    @Test
    void progressoSemMatriculaENegado() {
        var service = service();
        UUID lessonId = UUID.randomUUID();
        UUID moduleId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        when(catalog.findLessonById(lessonId)).thenReturn(Optional.of(
                new Lesson(lessonId, moduleId, "L1", 0, LessonKind.TEXT, 1)));
        when(catalog.findModuleById(moduleId)).thenReturn(Optional.of(
                new Module(moduleId, courseId, "M1", 0, 1)));
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.empty());
        assertThrows(ForbiddenException.class, () -> service.updateProgress(actor, lessonId,
                new UpdateProgressCommand(30, false)));
    }

    @Test
    void concluirUltimaAulaEmiteEventoDeConclusaoUmaVez() {
        var service = service();
        UUID lessonId = UUID.randomUUID();
        UUID moduleId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        when(catalog.findLessonById(lessonId)).thenReturn(Optional.of(
                new Lesson(lessonId, moduleId, "L1", 0, LessonKind.TEXT, 1)));
        when(catalog.findModuleById(moduleId)).thenReturn(Optional.of(
                new Module(moduleId, courseId, "M1", 0, 1)));
        Enrollment enrollment = new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE,
                Instant.now(), null);
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(enrollment));
        when(catalog.countLessonsByCourse(courseId)).thenReturn(1);
        when(learning.countCompletedLessons(actor, courseId)).thenReturn(1L);
        var progress = service.updateProgress(actor, lessonId,
                new UpdateProgressCommand(120, true));
        assertTrue(progress.completed());
        verify(outbox).publish(eq(actor), eq("enrollment"),
                eq("education.course.completed.v1"), any(String.class));
        verify(learning).markEnrollmentCompleted(eq(actor), eq(courseId), any(Instant.class));
    }
}

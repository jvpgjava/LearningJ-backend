package br.org.educacao.education.learning.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.catalog.domain.model.Lesson;
import br.org.educacao.education.catalog.domain.model.LessonKind;
import br.org.educacao.education.catalog.domain.model.Module;
import br.org.educacao.education.learning.application.port.in.LearningUseCase;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.learning.domain.model.LessonProgress;
import br.org.educacao.education.learning.domain.model.Note;
import br.org.educacao.education.shared.application.port.out.OutboxPort;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LearningServiceExtraTest {

    @Mock
    LearningStore learning;

    @Mock
    CatalogStore catalog;

    @Mock
    OutboxPort outbox;

    @Mock
    br.org.educacao.education.certificate.application.port.in.CertificateUseCase certificates;

    private final UUID actor = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();
    private final UUID lessonId = UUID.randomUUID();
    private final UUID moduleId = UUID.randomUUID();

    private LearningService service() {
        return new LearningService(learning, catalog, outbox, certificates);
    }

    private Course published() {
        return new Course(courseId, "java-basico", "Java", CourseStatus.PUBLISHED);
    }

    private void stubLesson() {
        when(catalog.findLessonById(lessonId)).thenReturn(Optional.of(
                new Lesson(lessonId, moduleId, "L1", 0, LessonKind.TEXT, 1)));
        when(catalog.findModuleById(moduleId)).thenReturn(Optional.of(
                new Module(moduleId, courseId, "M1", 0, 1)));
    }

    @Test
    void matriculaCanceladaEReativada() {
        var service = service();
        when(catalog.findCourseById(courseId)).thenReturn(Optional.of(published()));
        Enrollment cancelled = new Enrollment(actor, courseId, EnrollmentStatus.CANCELLED,
                Instant.now(), null);
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(cancelled));
        Enrollment reactivated = service.enroll(actor, courseId);
        assertEquals(EnrollmentStatus.ACTIVE, reactivated.status());
        verify(learning).saveEnrollment(any(Enrollment.class));
    }

    @Test
    void cancelarMatriculaJaCanceladaDaConflito() {
        var service = service();
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(
                new Enrollment(actor, courseId, EnrollmentStatus.CANCELLED, Instant.now(),
                        null)));
        assertThrows(ConflictException.class, () -> service.cancelEnrollment(actor, courseId));
    }

    @Test
    void cancelarMatriculaInexistenteDa404() {
        var service = service();
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.cancelEnrollment(actor, courseId));
    }

    @Test
    void painelComProgressoEUltimaPosicao() {
        var service = service();
        Enrollment enrollment = new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE,
                Instant.now(), null);
        when(learning.listEnrollmentsByUser(actor)).thenReturn(List.of(enrollment));
        when(catalog.findCourseById(courseId)).thenReturn(Optional.of(published()));
        when(catalog.countLessonsByCourse(courseId)).thenReturn(2);
        when(learning.countCompletedLessons(actor, courseId)).thenReturn(1L);
        when(learning.listProgressByUserAndCourse(actor, courseId)).thenReturn(List.of(
                new LessonProgress(actor, lessonId, courseId, 10, true, Instant.now())));
        var views = service.listMyEnrollments(actor);
        assertEquals(1, views.size());
        assertEquals(50.0, views.get(0).progressPercent());
        assertEquals(lessonId, views.get(0).lastLessonId());
    }

    @Test
    void progressoSemConclusaoNaoEmiteEvento() {
        var service = service();
        stubLesson();
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(
                new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE, Instant.now(), null)));
        var progress = service.updateProgress(actor, lessonId,
                new LearningUseCase.UpdateProgressCommand(45, false));
        assertEquals(45, progress.positionSeconds());
        verify(outbox, org.mockito.Mockito.never()).publish(any(UUID.class), any(String.class),
                any(String.class), any(String.class));
    }

    @Test
    void notasCrud() {
        var service = service();
        stubLesson();
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(
                new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE, Instant.now(), null)));
        Note created = service.createNote(actor, lessonId, "anotação");
        assertEquals("anotação", created.content());
        UUID noteId = created.id();
        when(learning.findNoteById(noteId)).thenReturn(Optional.of(created));
        when(learning.updateNote(any(Note.class), org.mockito.ArgumentMatchers.eq(actor)))
                .thenReturn(true);
        Note updated = service.updateNote(actor, noteId, "nova");
        assertEquals("nova", updated.content());
        when(learning.listNotesByUser(actor)).thenReturn(List.of(updated));
        assertEquals(1, service.listMyNotes(actor).size());
        when(learning.deleteNote(noteId, actor)).thenReturn(true);
        service.deleteNote(actor, noteId);
        when(learning.deleteNote(noteId, actor)).thenReturn(false);
        assertThrows(NotFoundException.class, () -> service.deleteNote(actor, noteId));
    }

    @Test
    void notaDeOutroUsuarioNaoEncontrada() {
        var service = service();
        UUID noteId = UUID.randomUUID();
        when(learning.findNoteById(noteId)).thenReturn(Optional.of(
                new Note(noteId, UUID.randomUUID(), lessonId, "x", Instant.now(),
                        Instant.now())));
        assertThrows(NotFoundException.class,
                () -> service.updateNote(actor, noteId, "y"));
    }

    @Test
    void favoritos() {
        var service = service();
        stubLesson();
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(
                new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE, Instant.now(), null)));
        service.addBookmark(actor, lessonId);
        verify(learning).saveBookmark(actor, lessonId);
        when(learning.listBookmarksByUser(actor)).thenReturn(List.of(lessonId));
        assertTrue(service.listMyBookmarks(actor).contains(lessonId));
        service.removeBookmark(actor, lessonId);
        verify(learning).deleteBookmark(actor, lessonId);
    }

    @Test
    void progressoInexistenteDa404() {
        var service = service();
        when(learning.findProgress(actor, lessonId)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.getProgress(actor, lessonId));
    }
}

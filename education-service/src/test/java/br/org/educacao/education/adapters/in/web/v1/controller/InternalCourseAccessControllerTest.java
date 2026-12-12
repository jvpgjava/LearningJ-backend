package br.org.educacao.education.adapters.in.web.v1.controller;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.catalog.domain.model.Lesson;
import br.org.educacao.education.catalog.domain.model.LessonKind;
import br.org.educacao.education.catalog.domain.model.Module;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class InternalCourseAccessControllerTest {

    private CatalogStore catalog;
    private CourseAccess access;
    private LearningStore learning;
    private InternalCourseAccessController controller;
    private final UUID courseId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        catalog = mock(CatalogStore.class);
        access = mock(CourseAccess.class);
        learning = mock(LearningStore.class);
        controller = new InternalCourseAccessController(catalog, access, learning);
        when(catalog.findCourseById(courseId)).thenReturn(Optional.of(
                new Course(courseId, "curso", "Curso", CourseStatus.PUBLISHED)));
        when(learning.findEnrollment(userId, courseId)).thenReturn(Optional.empty());
    }

    private InternalCourseAccessController.AccessCheckResponse check(UUID lessonId) {
        return controller.check(courseId,
                new InternalCourseAccessController.AccessCheckRequest(userId, lessonId));
    }

    @Test
    void alunoMatriculadoEmCursoPublicadoTemAcesso() {
        when(learning.findEnrollment(userId, courseId)).thenReturn(Optional.of(
                new Enrollment(userId, courseId, EnrollmentStatus.ACTIVE, Instant.now(), null)));
        var response = check(null);
        assertTrue(response.allowed());
        assertTrue(response.enrolled());
        assertFalse(response.canEdit());
    }

    @Test
    void semMatriculaNaoTemAcesso() {
        assertFalse(check(null).allowed());
    }

    @Test
    void editorTemAcessoMesmoSemMatricula() {
        when(access.canEdit(org.mockito.ArgumentMatchers.eq(userId), org.mockito.ArgumentMatchers.any())).thenReturn(true);
        var response = check(null);
        assertTrue(response.allowed());
        assertTrue(response.canEdit());
    }

    @Test
    void aulaDeOutroCursoNega() {
        when(learning.findEnrollment(userId, courseId)).thenReturn(Optional.of(
                new Enrollment(userId, courseId, EnrollmentStatus.ACTIVE, Instant.now(), null)));
        UUID lessonId = UUID.randomUUID();
        UUID moduleId = UUID.randomUUID();
        when(catalog.findLessonById(lessonId)).thenReturn(Optional.of(
                new Lesson(lessonId, moduleId, "Aula", 1, LessonKind.TEXT, 1)));
        when(catalog.findModuleById(moduleId)).thenReturn(Optional.of(
                new Module(moduleId, UUID.randomUUID(), "Módulo", 1, 1)));
        var response = check(lessonId);
        assertFalse(response.lessonBelongsToCourse());
        assertFalse(response.allowed());
    }

    @Test
    void cursoInexistenteEh404() {
        UUID missing = UUID.randomUUID();
        when(catalog.findCourseById(missing)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> controller.check(missing,
                new InternalCourseAccessController.AccessCheckRequest(userId, null)));
    }
}

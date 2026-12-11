package br.org.educacao.education.path.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.path.application.port.in.PathUseCase.AddCourseCommand;
import br.org.educacao.education.path.application.port.in.PathUseCase.CreatePathCommand;
import br.org.educacao.education.path.application.port.in.PathUseCase.SubmitProjectCommand;
import br.org.educacao.education.path.application.port.out.PathStore;
import br.org.educacao.education.path.domain.model.LearningPath;
import br.org.educacao.education.path.domain.model.PathCourse;
import br.org.educacao.education.path.domain.model.PathStatus;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PathServiceTest {

    @Mock
    PathStore store;

    @Mock
    CatalogStore catalog;

    @Mock
    LearningStore learning;

    @Mock
    CourseAccess access;

    private final UUID actor = UUID.randomUUID();
    private final UUID pathId = UUID.randomUUID();

    private PathService service() {
        return new PathService(store, catalog, learning, access);
    }

    private LearningPath draftPath() {
        return new LearningPath(pathId, "Trilha Java", null, actor, PathStatus.DRAFT,
                Instant.now());
    }

    @Test
    void publicarTrilhaExigeCursosPublicados() {
        UUID courseId = UUID.randomUUID();
        when(store.findPathById(pathId)).thenReturn(Optional.of(draftPath()));
        when(store.listPathCourses(pathId))
                .thenReturn(List.of(new PathCourse(pathId, courseId, 0, null)));
        when(access.requireCourse(courseId)).thenReturn(
                new Course(courseId, "java-basico", "Java", CourseStatus.DRAFT));
        assertThrows(ConflictException.class, () -> service().publishPath(actor, pathId));
    }

    @Test
    void adicionarCursoComPreRequisitoForaDaTrilhaDaConflito() {
        UUID courseId = UUID.randomUUID();
        UUID missing = UUID.randomUUID();
        when(store.findPathById(pathId)).thenReturn(Optional.of(draftPath()));
        when(access.requireCourse(courseId)).thenReturn(
                new Course(courseId, "java-basico", "Java", CourseStatus.PUBLISHED));
        when(store.listPathCourses(pathId)).thenReturn(List.of());
        assertThrows(ConflictException.class,
                () -> service().addCourse(actor, pathId,
                        new AddCourseCommand(courseId, missing)));
    }

    @Test
    void entregarProjetoExigeConclusaoDeCursoDaTrilha() {
        UUID courseId = UUID.randomUUID();
        LearningPath published = new LearningPath(pathId, "Trilha", null, actor,
                PathStatus.PUBLISHED, Instant.now());
        when(store.findPathById(pathId)).thenReturn(Optional.of(published));
        when(store.listPathCourses(pathId))
                .thenReturn(List.of(new PathCourse(pathId, courseId, 0, null)));
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.empty());
        assertThrows(ForbiddenException.class,
                () -> service().submitProject(actor, pathId,
                        new SubmitProjectCommand("Projeto", null,
                                "https://github.com/jvpgjava/projeto")));
    }

    @Test
    void entregarProjetoComUrlLocalRejeita() {
        UUID courseId = UUID.randomUUID();
        LearningPath published = new LearningPath(pathId, "Trilha", null, actor,
                PathStatus.PUBLISHED, Instant.now());
        when(store.findPathById(pathId)).thenReturn(Optional.of(published));
        when(store.listPathCourses(pathId))
                .thenReturn(List.of(new PathCourse(pathId, courseId, 0, null)));
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(
                new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE, Instant.now(),
                        Instant.now())));
        assertThrows(IllegalArgumentException.class,
                () -> service().submitProject(actor, pathId,
                        new SubmitProjectCommand("Projeto", null,
                                "https://192.168.1.1/projeto")));
    }

    @Test
    void progressoDaTrilhaAgregaCursos() {
        UUID courseId = UUID.randomUUID();
        LearningPath published = new LearningPath(pathId, "Trilha", null, actor,
                PathStatus.PUBLISHED, Instant.now());
        when(store.findPathById(pathId)).thenReturn(Optional.of(published));
        when(store.listPathCourses(pathId))
                .thenReturn(List.of(new PathCourse(pathId, courseId, 0, null)));
        when(access.requireCourse(courseId)).thenReturn(
                new Course(courseId, "java-basico", "Java", CourseStatus.PUBLISHED));
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(
                new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE, Instant.now(),
                        null)));
        when(catalog.countLessonsByCourse(courseId)).thenReturn(4);
        when(learning.countCompletedLessons(actor, courseId)).thenReturn(2L);
        var progress = service().myPathProgress(actor, pathId);
        assertEquals(50.0, progress.overallPercent());
        assertEquals(1, progress.courses().size());
    }

    @Test
    void criarTrilhaSemTituloRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> service().createPath(actor, new CreatePathCommand("", null)));
        org.mockito.Mockito.verify(store, org.mockito.Mockito.never())
                .savePath(any());
    }
}

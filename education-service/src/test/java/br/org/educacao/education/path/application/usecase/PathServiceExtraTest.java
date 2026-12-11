package br.org.educacao.education.path.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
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
import br.org.educacao.education.path.domain.model.PortfolioUrl;
import br.org.educacao.education.path.domain.model.ProjectSubmission;
import br.org.educacao.education.path.domain.model.SubmissionStatus;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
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
class PathServiceExtraTest {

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
    private final UUID courseId = UUID.randomUUID();

    private PathService service() {
        return new PathService(store, catalog, learning, access);
    }

    private LearningPath draft() {
        return new LearningPath(pathId, "Trilha", "desc", actor, PathStatus.DRAFT,
                Instant.now());
    }

    private LearningPath published() {
        return new LearningPath(pathId, "Trilha", "desc", actor, PathStatus.PUBLISHED,
                Instant.now());
    }

    private Course publishedCourse() {
        return new Course(courseId, "java-basico", "Java", CourseStatus.PUBLISHED);
    }

    @Test
    void criarAtualizarEPublicarTrilha() {
        var created = service().createPath(actor,
                new CreatePathCommand("Trilha", "desc"));
        assertEquals("Trilha", created.title());
        assertEquals(PathStatus.DRAFT, created.status());
        verify(store).savePath(any());
        when(store.findPathById(pathId)).thenReturn(Optional.of(draft()));
        var updated = service().updatePath(actor, pathId,
                new CreatePathCommand("Trilha 2", "nova"));
        assertEquals("Trilha 2", updated.title());
        when(store.listPathCourses(pathId))
                .thenReturn(List.of(new PathCourse(pathId, courseId, 0, null)));
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        var publishedPath = service().publishPath(actor, pathId);
        assertEquals(PathStatus.PUBLISHED, publishedPath.status());
    }

    @Test
    void atualizarTrilhaPublicadaDaConflito() {
        when(store.findPathById(pathId)).thenReturn(Optional.of(published()));
        assertThrows(ConflictException.class,
                () -> service().updatePath(actor, pathId,
                        new CreatePathCommand("X", null)));
    }

    @Test
    void trilhaDeOutroDonoENegada() {
        LearningPath other = new LearningPath(pathId, "Trilha", null, UUID.randomUUID(),
                PathStatus.DRAFT, Instant.now());
        when(store.findPathById(pathId)).thenReturn(Optional.of(other));
        assertThrows(ForbiddenException.class,
                () -> service().updatePath(actor, pathId,
                        new CreatePathCommand("X", null)));
        assertThrows(ForbiddenException.class,
                () -> service().listProjectSubmissions(actor, pathId));
        assertThrows(ForbiddenException.class, () -> service().getPath(actor, pathId));
    }

    @Test
    void adicionarERemoverCurso() {
        when(store.findPathById(pathId)).thenReturn(Optional.of(draft()));
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        when(store.listPathCourses(pathId)).thenReturn(List.of());
        var added = service().addCourse(actor, pathId,
                new AddCourseCommand(courseId, null));
        assertEquals(courseId, added.courseId());
        assertEquals(0, added.position());
        when(store.listPathCourses(pathId))
                .thenReturn(List.of(new PathCourse(pathId, courseId, 0, null)));
        assertThrows(ConflictException.class,
                () -> service().addCourse(actor, pathId,
                        new AddCourseCommand(courseId, null)));
        when(store.deletePathCourse(pathId, courseId)).thenReturn(true);
        service().removeCourse(actor, pathId, courseId);
        verify(store).deletePathCourse(pathId, courseId);
    }

    @Test
    void removerCursoQueEPreRequisitoDaConflito() {
        UUID other = UUID.randomUUID();
        when(store.findPathById(pathId)).thenReturn(Optional.of(draft()));
        when(store.listPathCourses(pathId)).thenReturn(List.of(
                new PathCourse(pathId, courseId, 0, null),
                new PathCourse(pathId, other, 1, courseId)));
        assertThrows(ConflictException.class,
                () -> service().removeCourse(actor, pathId, courseId));
        when(store.listPathCourses(pathId))
                .thenReturn(List.of(new PathCourse(pathId, courseId, 0, null)));
        when(store.deletePathCourse(pathId, courseId)).thenReturn(false);
        assertThrows(NotFoundException.class,
                () -> service().removeCourse(actor, pathId, courseId));
    }

    @Test
    void listarCursosEProgressoSemMatricula() {
        when(store.findPathById(pathId)).thenReturn(Optional.of(published()));
        when(store.listPathCourses(pathId))
                .thenReturn(List.of(new PathCourse(pathId, courseId, 0, null)));
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        assertEquals(1, service().listPathCourses(actor, pathId).size());
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.empty());
        when(catalog.countLessonsByCourse(courseId)).thenReturn(0);
        when(learning.countCompletedLessons(actor, courseId)).thenReturn(0L);
        var progress = service().myPathProgress(actor, pathId);
        assertEquals(0.0, progress.overallPercent());
        assertTrue(progress.courses().get(0).enrolled() == false);
    }

    @Test
    void entregarERevisarProjeto() {
        when(store.findPathById(pathId)).thenReturn(Optional.of(published()));
        when(store.listPathCourses(pathId))
                .thenReturn(List.of(new PathCourse(pathId, courseId, 0, null)));
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(
                new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE, Instant.now(),
                        Instant.now())));
        var submitted = service().submitProject(actor, pathId,
                new SubmitProjectCommand("Projeto", "desc",
                        "https://github.com/jvpgjava/projeto"));
        assertEquals(SubmissionStatus.SUBMITTED, submitted.status());
        UUID submissionId = submitted.id();
        when(store.findProjectSubmission(submissionId)).thenReturn(Optional.of(submitted));
        var reviewed = service().reviewProject(actor, pathId, submissionId, "ótimo");
        assertEquals(SubmissionStatus.REVIEWED, reviewed.status());
        assertEquals("ótimo", reviewed.feedback());
        assertTrue(reviewed.reviewedAt() != null);
        when(store.listProjectSubmissionsByPath(pathId)).thenReturn(List.of(reviewed));
        assertEquals(1, service().listProjectSubmissions(actor, pathId).size());
    }

    @Test
    void revisarEntregaDeOutraTrilhaDaNotFound() {
        ProjectSubmission other = new ProjectSubmission(UUID.randomUUID(), UUID.randomUUID(),
                actor, "P", null, new PortfolioUrl("https://github.com/jvpgjava/p"),
                SubmissionStatus.SUBMITTED, null, Instant.now(), null);
        when(store.findPathById(pathId)).thenReturn(Optional.of(published()));
        when(store.findProjectSubmission(other.id())).thenReturn(Optional.of(other));
        assertThrows(NotFoundException.class,
                () -> service().reviewProject(actor, pathId, other.id(), "x"));
    }
}

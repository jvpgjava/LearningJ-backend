package br.org.educacao.education.catalog.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

import br.org.educacao.education.catalog.application.port.in.CreatorCourseUseCase.CreateCourseCommand;
import br.org.educacao.education.catalog.application.port.in.CreatorCourseUseCase.CreateLessonCommand;
import br.org.educacao.education.catalog.application.port.in.CreatorCourseUseCase.CreateModuleCommand;
import br.org.educacao.education.catalog.application.port.in.CreatorCourseUseCase.UpdateCourseCommand;
import br.org.educacao.education.catalog.application.port.in.CreatorCourseUseCase.UpdateModuleCommand;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.query.CourseDetail;
import br.org.educacao.education.catalog.domain.model.Category;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseLevel;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.catalog.domain.model.LessonKind;
import br.org.educacao.education.catalog.domain.model.Module;
import br.org.educacao.education.catalog.domain.model.Tag;
import br.org.educacao.education.shared.application.port.out.AuthorizationPort;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CreatorCourseServiceExtraTest {

    @Mock
    CatalogStore catalog;

    @Mock
    CourseAccess access;

    @Mock
    CourseDetailAssembler assembler;

    @Mock
    AuthorizationPort authorization;

    private final UUID actor = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();

    private CreatorCourseService service() {
        return new CreatorCourseService(catalog, access, assembler, authorization);
    }

    private Course draft() {
        return new Course(courseId, "java-basico", "Java", CourseStatus.DRAFT);
    }

    @Test
    void criarCursoComCategoriaTagEPrerequisito() {
        var service = service();
        UUID prereqId = UUID.randomUUID();
        when(catalog.findCategoryBySlug("programacao")).thenReturn(Optional.of(
                new Category(UUID.randomUUID(), "programacao", "Programação")));
        when(catalog.findTagBySlug("java")).thenReturn(Optional.of(
                new Tag(UUID.randomUUID(), "java", "Java")));
        when(catalog.findCourseById(prereqId)).thenReturn(Optional.of(draft()));
        Course created = service.createCourse(actor, new CreateCourseCommand("novo", "Novo",
                null, CourseLevel.BEGINNER, 5, null, "programacao", List.of("java"),
                List.of("aprender"), List.of(prereqId)));
        assertEquals(CourseStatus.DRAFT, created.status());
    }

    @Test
    void criarCursoComCategoriaInexistenteFalha() {
        var service = service();
        when(catalog.findCategoryBySlug("inexistente")).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.createCourse(actor,
                new CreateCourseCommand("novo", "Novo", null, CourseLevel.ALL, 5, null,
                        "inexistente", List.of(), List.of(), List.of())));
    }

    @Test
    void atualizarCursoComVersaoCorreta() {
        var service = service();
        Course course = draft();
        when(access.requireCourse(courseId)).thenReturn(course);
        doNothing().when(access).requireEdit(actor, course);
        when(catalog.updateCourse(any(Course.class), org.mockito.ArgumentMatchers.eq(1)))
                .thenReturn(true);
        Course updated = service.updateCourse(actor, courseId,
                new UpdateCourseCommand("Java 2", "nova desc", CourseLevel.INTERMEDIATE, 20,
                        null, null, List.of(), List.of(), List.of(), 1));
        assertEquals("Java 2", updated.title());
        assertEquals(1, updated.version());
    }

    @Test
    void modulosEAulas() {
        var service = service();
        Course course = draft();
        when(access.requireCourse(courseId)).thenReturn(course);
        doNothing().when(access).requireEdit(actor, course);
        UUID moduleId = UUID.randomUUID();
        when(catalog.nextModulePosition(courseId)).thenReturn(0);
        Module module = service.addModule(actor, courseId,
                new CreateModuleCommand("M1", -1));
        assertEquals("M1", module.title());
        when(catalog.findModuleById(moduleId)).thenReturn(Optional.of(
                new Module(moduleId, courseId, "M1", 0, 1)));
        when(catalog.updateModule(any(Module.class),
                org.mockito.ArgumentMatchers.eq(1))).thenReturn(true);
        Module updated = service.updateModule(actor, courseId, moduleId,
                new UpdateModuleCommand("M1b", 0, 1));
        assertEquals("M1b", updated.title());
        when(catalog.nextLessonPosition(moduleId)).thenReturn(0);
        var lesson = service.addLesson(actor, courseId, moduleId,
                new CreateLessonCommand("L1", -1, LessonKind.VIDEO));
        assertEquals(LessonKind.VIDEO, lesson.kind());
        when(catalog.findLessonById(lesson.id())).thenReturn(Optional.of(lesson));
        service.deleteLesson(actor, courseId, moduleId, lesson.id());
        service.deleteModule(actor, courseId, moduleId);
    }

    @Test
    void aulaDeOutroModuloNaoEncontrada() {
        var service = service();
        Course course = draft();
        when(access.requireCourse(courseId)).thenReturn(course);
        doNothing().when(access).requireEdit(actor, course);
        UUID moduleId = UUID.randomUUID();
        UUID otherModuleId = UUID.randomUUID();
        when(catalog.findModuleById(moduleId)).thenReturn(Optional.of(
                new Module(moduleId, courseId, "M1", 0, 1)));
        when(catalog.findLessonById(any(UUID.class))).thenReturn(Optional.of(
                new br.org.educacao.education.catalog.domain.model.Lesson(
                        UUID.randomUUID(), otherModuleId, "L1", 0, LessonKind.TEXT, 1)));
        assertThrows(NotFoundException.class, () -> service.updateLesson(actor, courseId,
                moduleId, UUID.randomUUID(),
                new br.org.educacao.education.catalog.application.port.in
                        .CreatorCourseUseCase.UpdateLessonCommand("x", 0, LessonKind.TEXT, 1)));
    }

    @Test
    void getOwnCourseMontaDetalhe() {
        var service = service();
        Course course = draft();
        when(access.requireCourse(courseId)).thenReturn(course);
        doNothing().when(access).requireView(actor, course);
        CourseDetail detail = new CourseDetail(course, null, List.of(), List.of(), List.of(),
                List.of(), null);
        when(assembler.assemble(course, null)).thenReturn(detail);
        when(catalog.findScheduledAt(courseId)).thenReturn(Optional.empty());
        assertEquals(detail, service.getOwnCourse(actor, courseId));
        when(catalog.listCoursesByOwnerOrCollaborator(actor)).thenReturn(List.of(course));
        assertTrue(service.listOwnCourses(actor).contains(course));
    }
}

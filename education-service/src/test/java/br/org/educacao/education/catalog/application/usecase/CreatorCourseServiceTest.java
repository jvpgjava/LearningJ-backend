package br.org.educacao.education.catalog.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.education.catalog.application.port.in.CreatorCourseUseCase.CreateBlockCommand;
import br.org.educacao.education.catalog.application.port.in.CreatorCourseUseCase.CreateCourseCommand;
import br.org.educacao.education.catalog.application.port.in.CreatorCourseUseCase.UpdateCourseCommand;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.domain.model.BlockKind;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseLevel;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.catalog.domain.model.Lesson;
import br.org.educacao.education.catalog.domain.model.LessonKind;
import br.org.educacao.education.catalog.domain.model.Module;
import br.org.educacao.education.shared.application.port.out.AuthorizationPort;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CreatorCourseServiceTest {

    @Mock
    CatalogStore catalog;

    @Mock
    CourseAccess access;

    @Mock
    CourseDetailAssembler assembler;

    @Mock
    AuthorizationPort authorization;

    private final UUID actor = UUID.randomUUID();

    private CreatorCourseService service() {
        return new CreatorCourseService(catalog, access, assembler, authorization);
    }

    @Test
    void criarCursoExigePermissaoCourseCreate() {
        var service = service();
        doThrow(new ForbiddenException("sem permissão para course:create"))
                .when(authorization).require(actor, "course:create", "GLOBAL", null);
        assertThrows(ForbiddenException.class, () -> service.createCourse(actor,
                new CreateCourseCommand("java-basico", "Java Básico", null, CourseLevel.ALL,
                        10, null, null, List.of(), List.of(), List.of())));
    }

    @Test
    void slugDuplicadoDaConflito() {
        var service = service();
        when(catalog.slugExists("java-basico")).thenReturn(true);
        assertThrows(ConflictException.class, () -> service.createCourse(actor,
                new CreateCourseCommand("java-basico", "Java Básico", null, CourseLevel.ALL,
                        10, null, null, List.of(), List.of(), List.of())));
    }

    @Test
    void criarCursoSalvaComoRascunho() {
        var service = service();
        when(catalog.slugExists("java-basico")).thenReturn(false);
        Course created = service.createCourse(actor,
                new CreateCourseCommand("java-basico", "Java Básico", "desc",
                        CourseLevel.BEGINNER, 10, null, null, List.of(), List.of(), List.of()));
        assertEquals(CourseStatus.DRAFT, created.status());
        assertEquals(actor, created.ownerId());
        verify(catalog).saveCourse(any(Course.class));
    }

    @Test
    void atualizarComVersaoDesatualizadaDaConflito() {
        var service = service();
        UUID courseId = UUID.randomUUID();
        Course course = new Course(courseId, "java-basico", "Java", CourseStatus.DRAFT);
        when(access.requireCourse(courseId)).thenReturn(course);
        doNothing().when(access).requireEdit(actor, course);
        when(catalog.updateCourse(any(Course.class), eq(1))).thenReturn(false);
        assertThrows(ConflictException.class, () -> service.updateCourse(actor, courseId,
                new UpdateCourseCommand("Java 2", null, CourseLevel.ALL, 10, null, null,
                        List.of(), List.of(), List.of(), 1)));
    }

    @Test
    void blocoComScriptESanitizado() {
        var service = service();
        UUID courseId = UUID.randomUUID();
        UUID moduleId = UUID.randomUUID();
        UUID lessonId = UUID.randomUUID();
        Course course = new Course(courseId, "java-basico", "Java", CourseStatus.DRAFT);
        when(access.requireCourse(courseId)).thenReturn(course);
        doNothing().when(access).requireEdit(actor, course);
        when(catalog.findModuleById(moduleId)).thenReturn(Optional.of(
                new Module(moduleId, courseId, "M1", 0, 1)));
        when(catalog.findLessonById(lessonId)).thenReturn(Optional.of(
                new Lesson(lessonId, moduleId, "L1", 0, LessonKind.TEXT, 1)));
        when(catalog.nextBlockPosition(lessonId)).thenReturn(0);
        var block = service.addBlock(actor, courseId, moduleId, lessonId,
                new CreateBlockCommand(BlockKind.MARKDOWN,
                        "oi <script>alert(1)</script> fim", -1));
        assertEquals("oi  fim", block.content());
        verify(catalog).saveBlock(any());
    }

    @Test
    void editarCursoPublicadoDaConflito() {
        var service = service();
        UUID courseId = UUID.randomUUID();
        Course course = new Course(courseId, "java-basico", "Java", CourseStatus.PUBLISHED);
        when(access.requireCourse(courseId)).thenReturn(course);
        doNothing().when(access).requireEdit(actor, course);
        assertThrows(ConflictException.class, () -> service.updateCourse(actor, courseId,
                new UpdateCourseCommand("Java 2", null, CourseLevel.ALL, 10, null, null,
                        List.of(), List.of(), List.of(), 1)));
    }
}

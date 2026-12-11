package br.org.educacao.education.authoring.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.education.authoring.application.port.in.AuthoringUseCase.AddCollaboratorCommand;
import br.org.educacao.education.authoring.application.port.in.AuthoringUseCase.UpdateCollaboratorCommand;
import br.org.educacao.education.authoring.application.port.out.AuthoringStore;
import br.org.educacao.education.authoring.domain.model.Collaborator;
import br.org.educacao.education.authoring.domain.model.CourseRevision;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseLevel;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.shared.application.port.out.AuthorizationPort;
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
class AuthoringServiceExtraTest {

    @Mock
    CatalogStore catalog;

    @Mock
    AuthoringStore authoring;

    @Mock
    CourseAccess access;

    @Mock
    AuthorizationPort authorization;

    @Mock
    OutboxPort outbox;

    private final UUID actor = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();

    private AuthoringService service() {
        return new AuthoringService(catalog, authoring, access, authorization, outbox);
    }

    private Course course(CourseStatus status) {
        return new Course(courseId, "java-basico", "Java", status);
    }

    @Test
    void colaboradoresSomenteDono() {
        var service = service();
        Course draft = course(CourseStatus.DRAFT);
        when(access.requireCourse(courseId)).thenReturn(draft);
        doNothing().when(access).requireOwner(actor, draft);
        UUID collaboratorId = UUID.randomUUID();
        var added = service.addCollaborator(actor, courseId,
                new AddCollaboratorCommand(collaboratorId, true, false));
        assertEquals(collaboratorId, added.userId());
        when(authoring.findCollaborator(courseId, collaboratorId)).thenReturn(Optional.of(
                new Collaborator(courseId, collaboratorId, true, false)));
        var updated = service.updateCollaborator(actor, courseId, collaboratorId,
                new UpdateCollaboratorCommand(true, true));
        assertTrue(updated.canPublish());
        when(authoring.listCollaborators(courseId)).thenReturn(List.of(added));
        doNothing().when(access).requireView(actor, draft);
        assertEquals(1, service.listCollaborators(actor, courseId).size());
        service.removeCollaborator(actor, courseId, collaboratorId);
        verify(authoring).deleteCollaborator(courseId, collaboratorId);
    }

    @Test
    void donoNaoPodeSerColaborador() {
        var service = service();
        Course draft = new Course(courseId, "java-basico", "Java", "desc", CourseLevel.ALL,
                null, null, actor, CourseStatus.DRAFT, 1);
        when(access.requireCourse(courseId)).thenReturn(draft);
        doNothing().when(access).requireOwner(actor, draft);
        assertThrows(ConflictException.class, () -> service.addCollaborator(actor, courseId,
                new AddCollaboratorCommand(actor, true, false)));
    }

    @Test
    void agendarExigeAprovadoEFuturo() {
        var service = service();
        Course draft = course(CourseStatus.DRAFT);
        when(access.requireCourse(courseId)).thenReturn(draft);
        doNothing().when(access).requirePublish(actor, draft);
        assertThrows(ConflictException.class, () -> service.schedulePublication(actor, courseId,
                Instant.now().plusSeconds(3600)));
        Course approved = course(CourseStatus.APPROVED);
        when(access.requireCourse(courseId)).thenReturn(approved);
        doNothing().when(access).requirePublish(actor, approved);
        assertThrows(IllegalArgumentException.class, () -> service.schedulePublication(actor,
                courseId, Instant.now().minusSeconds(10)));
        Course scheduled = service.schedulePublication(actor, courseId,
                Instant.now().plusSeconds(3600));
        assertEquals(CourseStatus.APPROVED, scheduled.status());
        verify(catalog).updateCourseScheduledAt(eq(courseId), any(Instant.class));
    }

    @Test
    void arquivarPublicado() {
        var service = service();
        Course published = course(CourseStatus.PUBLISHED);
        when(access.requireCourse(courseId)).thenReturn(published);
        doNothing().when(access).requirePublish(actor, published);
        assertEquals(CourseStatus.ARCHIVED,
                service.archiveCourse(actor, courseId).status());
    }

    @Test
    void restaurarRevisaoCriaNovaRevisaoEDraft() {
        var service = service();
        Course published = course(CourseStatus.PUBLISHED);
        when(access.requireCourse(courseId)).thenReturn(published);
        doNothing().when(access).requireEdit(actor, published);
        CourseRevision revision = new CourseRevision(UUID.randomUUID(), courseId, 1,
                "Java Antigo", "desc antiga", CourseLevel.BEGINNER, 5, null, actor,
                Instant.now());
        when(authoring.findRevision(courseId, 1)).thenReturn(Optional.of(revision));
        when(authoring.nextRevisionVersion(courseId)).thenReturn(2);
        when(catalog.updateCourse(any(Course.class),
                org.mockito.ArgumentMatchers.eq(0))).thenReturn(true);
        Course restored = service.restoreRevision(actor, courseId, 1);
        assertEquals("Java Antigo", restored.title());
        assertEquals(CourseStatus.DRAFT, restored.status());
    }

    @Test
    void restaurarRevisaoInexistenteFalha() {
        var service = service();
        Course draft = course(CourseStatus.DRAFT);
        when(access.requireCourse(courseId)).thenReturn(draft);
        doNothing().when(access).requireEdit(actor, draft);
        when(authoring.findRevision(courseId, 99)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class,
                () -> service.restoreRevision(actor, courseId, 99));
    }

    @Test
    void publicarAgendadosSomenteAprovados() {
        var service = service();
        Course approved = course(CourseStatus.APPROVED);
        Course draft = new Course(UUID.randomUUID(), "outro", "Outro", CourseStatus.DRAFT);
        when(authoring.findDueScheduledCourses(any(Instant.class)))
                .thenReturn(List.of(approved, draft));
        service.publishDueCourses();
        verify(catalog).updateCourseStatus(courseId, "PUBLISHED", 1);
        verify(outbox).publish(eq(courseId), eq("course"),
                eq("education.course.published.v1"), any(String.class));
    }

    @Test
    void filaDeRevisaoListaEmRevisao() {
        var service = service();
        when(authoring.listCoursesByStatus(CourseStatus.IN_REVIEW))
                .thenReturn(List.of(course(CourseStatus.IN_REVIEW)));
        assertEquals(1, service.listReviewQueue(actor).size());
    }
}

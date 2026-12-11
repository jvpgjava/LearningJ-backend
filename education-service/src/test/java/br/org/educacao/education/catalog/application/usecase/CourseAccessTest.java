package br.org.educacao.education.catalog.application.usecase;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import br.org.educacao.education.authoring.application.port.out.AuthoringStore;
import br.org.educacao.education.authoring.domain.model.Collaborator;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.shared.application.port.out.AuthorizationPort;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CourseAccessTest {

    @Mock
    CatalogStore catalog;

    @Mock
    AuthoringStore authoring;

    @Mock
    AuthorizationPort authorization;

    private final UUID owner = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();

    private CourseAccess access() {
        return new CourseAccess(catalog, authoring, authorization);
    }

    private Course course(CourseStatus status) {
        return new Course(courseId, "java-basico", "Java", "desc",
                br.org.educacao.education.catalog.domain.model.CourseLevel.ALL, null, null,
                owner, status, 1);
    }

    @Test
    void donoPodeTudo() {
        var access = access();
        Course draft = course(CourseStatus.DRAFT);
        assertTrue(access.canEdit(owner, draft));
        assertTrue(access.canPublish(owner, draft));
        assertTrue(access.canView(owner, draft));
        access.requireOwner(owner, draft);
    }

    @Test
    void estranhoNaoVeRascunho() {
        var access = access();
        when(authoring.isCollaborator(courseId, stranger)).thenReturn(false);
        assertFalse(access.canView(stranger, course(CourseStatus.DRAFT)));
        assertThrows(NotFoundException.class,
                () -> access.requireView(stranger, course(CourseStatus.DRAFT)));
    }

    @Test
    void qualquerUmVePublicado() {
        assertTrue(access().canView(stranger, course(CourseStatus.PUBLISHED)));
    }

    @Test
    void colaboradorComEdicaoPodeEditarMasNaoPublicar() {
        var access = access();
        Course draft = course(CourseStatus.DRAFT);
        when(authoring.findCollaborator(courseId, stranger)).thenReturn(Optional.of(
                new Collaborator(courseId, stranger, true, false)));
        assertTrue(access.canEdit(stranger, draft));
        when(authorization.isAllowed(stranger, "course:publish", "COURSE", courseId))
                .thenReturn(false);
        assertFalse(access.canPublish(stranger, draft));
    }

    @Test
    void concessaoIdentityValeParaPublicar() {
        var access = access();
        Course approved = course(CourseStatus.APPROVED);
        when(authoring.findCollaborator(courseId, stranger)).thenReturn(Optional.empty());
        when(authorization.isAllowed(stranger, "course:publish", "COURSE", courseId))
                .thenReturn(true);
        assertTrue(access.canPublish(stranger, approved));
    }

    @Test
    void falhaNoIdentityNegaAcesso() {
        var access = access();
        Course draft = course(CourseStatus.DRAFT);
        when(authoring.findCollaborator(courseId, stranger)).thenReturn(Optional.empty());
        when(authorization.isAllowed(stranger, "course:edit", "COURSE", courseId))
                .thenReturn(false);
        assertFalse(access.canEdit(stranger, draft));
        assertThrows(ForbiddenException.class, () -> access.requireEdit(stranger, draft));
        assertThrows(ForbiddenException.class, () -> access.requireOwner(stranger, draft));
    }

    @Test
    void cursoInexistenteDa404() {
        when(catalog.findCourseById(courseId)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> access().requireCourse(courseId));
    }
}

package br.org.educacao.education.catalog.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.org.educacao.education.authoring.application.port.out.AuthoringStore;
import br.org.educacao.education.authoring.domain.model.Collaborator;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseLevel;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.shared.application.port.out.AuthorizationPort;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CourseAccessExtraTest {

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
        return new Course(courseId, "java-basico", "Java", "desc", CourseLevel.ALL, null,
                null, owner, status, 1);
    }

    @Test
    void atorNuloNaoEDono() {
        assertFalse(access().isOwner(course(CourseStatus.DRAFT), null));
    }

    @Test
    void colaboradorVeRascunho() {
        when(authoring.isCollaborator(courseId, stranger)).thenReturn(true);
        assertTrue(access().canView(stranger, course(CourseStatus.DRAFT)));
    }

    @Test
    void colaboradorComPublicacaoPodeEditar() {
        when(authoring.findCollaborator(courseId, stranger)).thenReturn(Optional.of(
                new Collaborator(courseId, stranger, false, true)));
        assertTrue(access().canEdit(stranger, course(CourseStatus.DRAFT)));
        verifyNoInteractions(authorization);
    }

    @Test
    void colaboradorComPublicacaoPodePublicarSemIdentity() {
        when(authoring.findCollaborator(courseId, stranger)).thenReturn(Optional.of(
                new Collaborator(courseId, stranger, false, true)));
        assertTrue(access().canPublish(stranger, course(CourseStatus.APPROVED)));
        verifyNoInteractions(authorization);
    }

    @Test
    void concessaoIdentityValeParaEditar() {
        when(authoring.findCollaborator(courseId, stranger)).thenReturn(Optional.empty());
        when(authorization.isAllowed(stranger, "course:edit", "COURSE", courseId))
                .thenReturn(true);
        assertTrue(access().canEdit(stranger, course(CourseStatus.DRAFT)));
    }

    @Test
    void publicarSemPermissaoLancaForbidden() {
        when(authoring.findCollaborator(courseId, stranger)).thenReturn(Optional.of(
                new Collaborator(courseId, stranger, true, false)));
        when(authorization.isAllowed(stranger, "course:publish", "COURSE", courseId))
                .thenReturn(false);
        assertThrows(ForbiddenException.class,
                () -> access().requirePublish(stranger, course(CourseStatus.APPROVED)));
    }

    @Test
    void cursoExistenteRetornado() {
        Course draft = course(CourseStatus.DRAFT);
        when(catalog.findCourseById(courseId)).thenReturn(Optional.of(draft));
        assertEquals(draft, access().requireCourse(courseId));
    }
}

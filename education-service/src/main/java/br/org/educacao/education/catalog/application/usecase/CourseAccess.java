package br.org.educacao.education.catalog.application.usecase;

import br.org.educacao.education.authoring.application.port.out.AuthoringStore;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.shared.application.port.out.AuthorizationPort;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Regra de acesso a cursos: dono tem tudo; colaborador local tem o que
 * lhe foi concedido; concessões de curso no identity-service
 * (course:edit / course:publish, escopo COURSE) também valem. Qualquer
 * falha na consulta ao identity nega (fail-closed).
 */
@Component
public class CourseAccess {

    private final CatalogStore catalog;
    private final AuthoringStore authoring;
    private final AuthorizationPort authorization;

    public CourseAccess(CatalogStore catalog, AuthoringStore authoring,
                        AuthorizationPort authorization) {
        this.catalog = catalog;
        this.authoring = authoring;
        this.authorization = authorization;
    }

    public Course requireCourse(UUID courseId) {
        return catalog.findCourseById(courseId)
                .orElseThrow(() -> new NotFoundException("curso não encontrado"));
    }

    public boolean isOwner(Course course, UUID actorId) {
        return actorId != null && actorId.equals(course.ownerId());
    }

    public boolean canView(UUID actorId, Course course) {
        if (course.status() == CourseStatus.PUBLISHED) {
            return true;
        }
        return isOwner(course, actorId) || authoring.isCollaborator(course.id(), actorId);
    }

    public void requireView(UUID actorId, Course course) {
        if (!canView(actorId, course)) {
            throw new NotFoundException("curso não encontrado");
        }
    }

    public boolean canEdit(UUID actorId, Course course) {
        if (isOwner(course, actorId)) {
            return true;
        }
        return authoring.findCollaborator(course.id(), actorId)
                .map(c -> c.canEdit() || c.canPublish())
                .orElse(false)
                || authorization.isAllowed(actorId, "course:edit", "COURSE", course.id());
    }

    public void requireEdit(UUID actorId, Course course) {
        if (!canEdit(actorId, course)) {
            throw new ForbiddenException("sem permissão para editar este curso");
        }
    }

    public boolean canPublish(UUID actorId, Course course) {
        if (isOwner(course, actorId)) {
            return true;
        }
        return authoring.findCollaborator(course.id(), actorId)
                .map(c -> c.canPublish())
                .orElse(false)
                || authorization.isAllowed(actorId, "course:publish", "COURSE", course.id());
    }

    public void requirePublish(UUID actorId, Course course) {
        if (!canPublish(actorId, course)) {
            throw new ForbiddenException("sem permissão para publicar este curso");
        }
    }

    public void requireOwner(UUID actorId, Course course) {
        if (!isOwner(course, actorId)) {
            throw new ForbiddenException("somente o dono do curso");
        }
    }
}

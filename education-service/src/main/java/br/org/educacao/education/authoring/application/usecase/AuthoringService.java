package br.org.educacao.education.authoring.application.usecase;

import br.org.educacao.education.authoring.application.port.in.AuthoringUseCase;
import br.org.educacao.education.authoring.application.port.out.AuthoringStore;
import br.org.educacao.education.authoring.domain.model.Collaborator;
import br.org.educacao.education.authoring.domain.model.CourseRevision;
import br.org.educacao.education.authoring.domain.model.Review;
import br.org.educacao.education.authoring.domain.model.ReviewDecision;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.catalog.domain.service.CourseLifecycle;
import br.org.educacao.education.shared.application.port.out.AuthorizationPort;
import br.org.educacao.education.shared.application.port.out.OutboxPort;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthoringService implements AuthoringUseCase {

    private final CatalogStore catalog;
    private final AuthoringStore authoring;
    private final CourseAccess access;
    private final AuthorizationPort authorization;
    private final OutboxPort outbox;

    public AuthoringService(CatalogStore catalog, AuthoringStore authoring, CourseAccess access,
                            AuthorizationPort authorization, OutboxPort outbox) {
        this.catalog = catalog;
        this.authoring = authoring;
        this.access = access;
        this.authorization = authorization;
        this.outbox = outbox;
    }

    @Override
    @Transactional
    public Collaborator addCollaborator(UUID actorId, UUID courseId,
                                        AddCollaboratorCommand command) {
        Course course = access.requireCourse(courseId);
        access.requireOwner(actorId, course);
        if (command.userId().equals(course.ownerId())) {
            throw new ConflictException("o dono já tem acesso total ao curso");
        }
        Collaborator collaborator = new Collaborator(courseId, command.userId(),
                command.canEdit(), command.canPublish());
        authoring.saveCollaborator(collaborator);
        return collaborator;
    }

    @Override
    @Transactional
    public Collaborator updateCollaborator(UUID actorId, UUID courseId, UUID userId,
                                           UpdateCollaboratorCommand command) {
        Course course = access.requireCourse(courseId);
        access.requireOwner(actorId, course);
        authoring.findCollaborator(courseId, userId)
                .orElseThrow(() -> new NotFoundException("colaborador não encontrado"));
        Collaborator updated = new Collaborator(courseId, userId,
                command.canEdit(), command.canPublish());
        authoring.updateCollaborator(updated);
        return updated;
    }

    @Override
    @Transactional
    public void removeCollaborator(UUID actorId, UUID courseId, UUID userId) {
        Course course = access.requireCourse(courseId);
        access.requireOwner(actorId, course);
        authoring.deleteCollaborator(courseId, userId);
    }

    @Override
    public List<Collaborator> listCollaborators(UUID actorId, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requireView(actorId, course);
        return authoring.listCollaborators(courseId);
    }

    @Override
    @Transactional
    public Course submitReview(UUID actorId, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requireEdit(actorId, course);
        CourseLifecycle.requireTransition(course.status(), CourseStatus.IN_REVIEW);
        Course updated = transition(course, CourseStatus.IN_REVIEW);
        saveRevision(updated, actorId);
        return updated;
    }

    @Override
    @Transactional
    public Review reviewCourse(UUID actorId, UUID courseId, ReviewCommand command) {
        authorization.require(actorId, "creator:review", "GLOBAL", null);
        Course course = access.requireCourse(courseId);
        CourseStatus target = command.decision() == ReviewDecision.APPROVE
                ? CourseStatus.APPROVED : CourseStatus.DRAFT;
        CourseLifecycle.requireTransition(course.status(), target);
        Review review = new Review(UUID.randomUUID(), courseId, actorId, command.decision(),
                command.comment(), Instant.now());
        authoring.saveReview(review);
        transition(course, target);
        return review;
    }

    @Override
    @Transactional
    public Course publishCourse(UUID actorId, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requirePublish(actorId, course);
        CourseLifecycle.requireTransition(course.status(), CourseStatus.PUBLISHED);
        Course published = transition(course, CourseStatus.PUBLISHED);
        catalog.updateCourseScheduledAt(courseId, null);
        saveRevision(published, actorId);
        outbox.publish(courseId, "course", "education.course.published.v1",
                "{\"courseId\":\"" + courseId + "\",\"version\":" + published.version() + "}");
        return published;
    }

    @Override
    @Transactional
    public Course archiveCourse(UUID actorId, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requirePublish(actorId, course);
        CourseLifecycle.requireTransition(course.status(), CourseStatus.ARCHIVED);
        return transition(course, CourseStatus.ARCHIVED);
    }

    @Override
    @Transactional
    public Course schedulePublication(UUID actorId, UUID courseId, Instant publishAt) {
        Course course = access.requireCourse(courseId);
        access.requirePublish(actorId, course);
        if (course.status() != CourseStatus.APPROVED) {
            throw new ConflictException("somente curso APPROVED pode ser agendado");
        }
        if (publishAt == null || !publishAt.isAfter(Instant.now())) {
            throw new IllegalArgumentException("publishAt deve ser uma data UTC futura");
        }
        catalog.updateCourseScheduledAt(courseId, publishAt);
        return course;
    }

    @Override
    public List<CourseRevision> listRevisions(UUID actorId, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requireView(actorId, course);
        return authoring.listRevisions(courseId);
    }

    @Override
    @Transactional
    public Course restoreRevision(UUID actorId, UUID courseId, int version) {
        Course course = access.requireCourse(courseId);
        access.requireEdit(actorId, course);
        CourseRevision revision = authoring.findRevision(courseId, version)
                .orElseThrow(() -> new NotFoundException("revisão não encontrada"));
        saveRevision(course, actorId);
        Course restored = new Course(course.id(), course.slug(), revision.title(),
                revision.description(), revision.level(), revision.workloadHours(),
                revision.coverUrl(), course.ownerId(), CourseStatus.DRAFT, course.version() + 1);
        if (!catalog.updateCourse(restored, course.version())) {
            throw new ConflictException("versão desatualizada; recarregue o curso");
        }
        return restored;
    }

    @Override
    public List<Course> listReviewQueue(UUID actorId) {
        authorization.require(actorId, "creator:review", "GLOBAL", null);
        return authoring.listCoursesByStatus(CourseStatus.IN_REVIEW);
    }

    @Override
    @Transactional
    public void publishDueCourses() {
        for (Course course : authoring.findDueScheduledCourses(Instant.now())) {
            if (course.status() != CourseStatus.APPROVED) {
                continue;
            }
            Course published = transition(course, CourseStatus.PUBLISHED);
            catalog.updateCourseScheduledAt(course.id(), null);
            outbox.publish(course.id(), "course", "education.course.published.v1",
                    "{\"courseId\":\"" + course.id() + "\",\"version\":" + published.version() + "}");
        }
    }

    private Course transition(Course course, CourseStatus target) {
        Course updated = course.withStatus(target, course.version() + 1);
        catalog.updateCourseStatus(course.id(), target.name(), updated.version());
        return updated;
    }

    private void saveRevision(Course course, UUID actorId) {
        int version = authoring.nextRevisionVersion(course.id());
        authoring.saveRevision(new CourseRevision(UUID.randomUUID(), course.id(), version,
                course.title(), course.description(), course.level(), course.workloadHours(),
                course.coverUrl(), actorId, Instant.now()));
    }
}

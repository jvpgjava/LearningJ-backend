package br.org.educacao.education.path.application.usecase;

import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.path.application.port.in.PathUseCase;
import br.org.educacao.education.path.application.port.out.PathStore;
import br.org.educacao.education.path.domain.model.LearningPath;
import br.org.educacao.education.path.domain.model.PathCourse;
import br.org.educacao.education.path.domain.model.PathStatus;
import br.org.educacao.education.path.domain.model.PortfolioUrl;
import br.org.educacao.education.path.domain.model.ProjectSubmission;
import br.org.educacao.education.path.domain.model.SubmissionStatus;
import br.org.educacao.education.path.domain.service.PathCycleGuard;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PathService implements PathUseCase {

    private final PathStore store;
    private final CatalogStore catalog;
    private final LearningStore learning;
    private final CourseAccess access;

    public PathService(PathStore store, CatalogStore catalog, LearningStore learning,
                       CourseAccess access) {
        this.store = store;
        this.catalog = catalog;
        this.learning = learning;
        this.access = access;
    }

    @Override
    @Transactional
    public LearningPath createPath(UUID actorId, CreatePathCommand command) {
        LearningPath path = new LearningPath(UUID.randomUUID(), command.title(),
                command.description(), actorId, PathStatus.DRAFT, Instant.now());
        store.savePath(path);
        return path;
    }

    @Override
    @Transactional
    public LearningPath updatePath(UUID actorId, UUID pathId, CreatePathCommand command) {
        LearningPath path = requireOwner(actorId, pathId);
        if (path.status() == PathStatus.PUBLISHED) {
            throw new ConflictException("trilha publicada não pode ser editada");
        }
        LearningPath updated = new LearningPath(path.id(), command.title(),
                command.description(), path.ownerId(), path.status(), path.createdAt());
        store.updatePath(updated);
        return updated;
    }

    @Override
    @Transactional
    public LearningPath publishPath(UUID actorId, UUID pathId) {
        LearningPath path = requireOwner(actorId, pathId);
        List<PathCourse> courses = store.listPathCourses(pathId);
        if (courses.isEmpty()) {
            throw new ConflictException("trilha sem cursos não pode ser publicada");
        }
        for (PathCourse entry : courses) {
            Course course = access.requireCourse(entry.courseId());
            if (course.status() != CourseStatus.PUBLISHED) {
                throw new ConflictException("curso " + course.slug() + " não está publicado");
            }
        }
        LearningPath published = new LearningPath(path.id(), path.title(),
                path.description(), path.ownerId(), PathStatus.PUBLISHED, path.createdAt());
        store.updatePath(published);
        return published;
    }

    @Override
    public List<LearningPath> listPublishedPaths() {
        return store.listPublishedPaths();
    }

    @Override
    public LearningPath getPath(UUID actorId, UUID pathId) {
        LearningPath path = store.findPathById(pathId)
                .orElseThrow(() -> new NotFoundException("trilha não encontrada"));
        if (path.status() != PathStatus.PUBLISHED) {
            requireOwner(actorId, pathId);
        }
        return path;
    }

    @Override
    public List<PathCourse> listPathCourses(UUID actorId, UUID pathId) {
        getPath(actorId, pathId);
        return store.listPathCourses(pathId);
    }

    @Override
    @Transactional
    public PathCourse addCourse(UUID actorId, UUID pathId, AddCourseCommand command) {
        LearningPath path = requireOwner(actorId, pathId);
        if (path.status() == PathStatus.PUBLISHED) {
            throw new ConflictException("trilha publicada não aceita novos cursos");
        }
        Course course = access.requireCourse(command.courseId());
        access.requireEdit(actorId, course);
        List<PathCourse> current = store.listPathCourses(pathId);
        if (current.stream().anyMatch(c -> c.courseId().equals(command.courseId()))) {
            throw new ConflictException("curso já está na trilha");
        }
        if (command.prerequisiteCourseId() != null
                && current.stream().noneMatch(c -> c.courseId()
                        .equals(command.prerequisiteCourseId()))) {
            throw new ConflictException("pré-requisito deve ser um curso da trilha");
        }
        List<PathCourse> next = new ArrayList<>(current);
        PathCourse entry = new PathCourse(pathId, command.courseId(), current.size(),
                command.prerequisiteCourseId());
        next.add(entry);
        PathCycleGuard.requireAcyclic(next);
        store.savePathCourse(entry);
        return entry;
    }

    @Override
    @Transactional
    public void removeCourse(UUID actorId, UUID pathId, UUID courseId) {
        LearningPath path = requireOwner(actorId, pathId);
        if (path.status() == PathStatus.PUBLISHED) {
            throw new ConflictException("trilha publicada não aceita remoção de curso");
        }
        if (store.listPathCourses(pathId).stream()
                .anyMatch(c -> courseId.equals(c.prerequisiteCourseId()))) {
            throw new ConflictException("curso é pré-requisito de outro curso da trilha");
        }
        if (!store.deletePathCourse(pathId, courseId)) {
            throw new NotFoundException("curso não está na trilha");
        }
    }

    @Override
    public PathProgress myPathProgress(UUID actorId, UUID pathId) {
        LearningPath path = getPath(actorId, pathId);
        List<PathCourseProgress> progress = new ArrayList<>();
        for (PathCourse entry : store.listPathCourses(pathId)) {
            Course course = access.requireCourse(entry.courseId());
            var enrollment = learning.findEnrollment(actorId, entry.courseId());
            long total = catalog.countLessonsByCourse(entry.courseId());
            long done = learning.countCompletedLessons(actorId, entry.courseId());
            double percent = total == 0 ? 0.0 : done * 100.0 / total;
            progress.add(new PathCourseProgress(entry.courseId(), course.title(),
                    enrollment.map(e -> e.isActive()).orElse(false),
                    enrollment.map(e -> e.isCompleted()).orElse(false), percent));
        }
        double overall = progress.isEmpty() ? 0.0
                : progress.stream().mapToDouble(PathCourseProgress::progressPercent).average()
                        .orElse(0.0);
        return new PathProgress(path, progress, overall);
    }

    @Override
    @Transactional
    public ProjectSubmission submitProject(UUID actorId, UUID pathId,
                                           SubmitProjectCommand command) {
        LearningPath path = store.findPathById(pathId)
                .orElseThrow(() -> new NotFoundException("trilha não encontrada"));
        if (path.status() != PathStatus.PUBLISHED) {
            throw new ConflictException("trilha não publicada");
        }
        for (PathCourse entry : store.listPathCourses(pathId)) {
            if (learning.findEnrollment(actorId, entry.courseId())
                    .map(e -> e.isCompleted()).orElse(false)) {
                ProjectSubmission submission = new ProjectSubmission(UUID.randomUUID(), pathId,
                        actorId, command.title(), command.description(),
                        new PortfolioUrl(command.portfolioUrl()), SubmissionStatus.SUBMITTED,
                        null, Instant.now(), null);
                store.saveProjectSubmission(submission);
                return submission;
            }
        }
        throw new ForbiddenException("conclua ao menos um curso da trilha para entregar");
    }

    @Override
    public List<ProjectSubmission> listProjectSubmissions(UUID actorId, UUID pathId) {
        requireOwner(actorId, pathId);
        return store.listProjectSubmissionsByPath(pathId);
    }

    @Override
    @Transactional
    public ProjectSubmission reviewProject(UUID actorId, UUID pathId, UUID submissionId,
                                           String feedback) {
        requireOwner(actorId, pathId);
        ProjectSubmission submission = store.findProjectSubmission(submissionId)
                .filter(s -> s.pathId().equals(pathId))
                .orElseThrow(() -> new NotFoundException("entrega não encontrada"));
        ProjectSubmission reviewed = new ProjectSubmission(submission.id(), submission.pathId(),
                submission.userId(), submission.title(), submission.description(),
                submission.portfolioUrl(), SubmissionStatus.REVIEWED, feedback,
                submission.submittedAt(), Instant.now());
        store.updateProjectSubmission(reviewed);
        return reviewed;
    }

    private LearningPath requireOwner(UUID actorId, UUID pathId) {
        LearningPath path = store.findPathById(pathId)
                .orElseThrow(() -> new NotFoundException("trilha não encontrada"));
        if (!path.ownerId().equals(actorId)) {
            throw new ForbiddenException("somente o dono da trilha");
        }
        return path;
    }
}

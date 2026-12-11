package br.org.educacao.education.learning.application.usecase;

import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.catalog.domain.model.Lesson;
import br.org.educacao.education.catalog.domain.model.Module;
import br.org.educacao.education.catalog.domain.service.CourseLifecycle;
import br.org.educacao.education.certificate.application.port.in.CertificateUseCase;
import br.org.educacao.education.learning.application.port.in.LearningUseCase;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.learning.domain.model.LessonProgress;
import br.org.educacao.education.learning.domain.model.Note;
import br.org.educacao.education.shared.application.port.out.OutboxPort;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LearningService implements LearningUseCase {

    private static final Logger log = LoggerFactory.getLogger(LearningService.class);

    private final LearningStore learning;
    private final CatalogStore catalog;
    private final OutboxPort outbox;
    private final CertificateUseCase certificates;

    public LearningService(LearningStore learning, CatalogStore catalog, OutboxPort outbox,
                           CertificateUseCase certificates) {
        this.learning = learning;
        this.catalog = catalog;
        this.outbox = outbox;
        this.certificates = certificates;
    }

    @Override
    @Transactional
    public Enrollment enroll(UUID actorId, UUID courseId) {
        Course course = catalog.findCourseById(courseId)
                .orElseThrow(() -> new NotFoundException("curso não encontrado"));
        if (!CourseLifecycle.canEnroll(course.status())) {
            throw new ConflictException("curso " + course.status() + " não aceita matrícula");
        }
        return learning.findEnrollment(actorId, courseId)
                .map(existing -> {
                    if (existing.isActive()) {
                        return existing;
                    }
                    Enrollment reactivated = new Enrollment(actorId, courseId,
                            EnrollmentStatus.ACTIVE, Instant.now(), null);
                    learning.saveEnrollment(reactivated);
                    return reactivated;
                })
                .orElseGet(() -> {
                    Enrollment enrollment = new Enrollment(actorId, courseId,
                            EnrollmentStatus.ACTIVE, Instant.now(), null);
                    learning.saveEnrollment(enrollment);
                    return enrollment;
                });
    }

    @Override
    @Transactional
    public void cancelEnrollment(UUID actorId, UUID courseId) {
        Enrollment enrollment = learning.findEnrollment(actorId, courseId)
                .orElseThrow(() -> new NotFoundException("matrícula não encontrada"));
        if (!enrollment.isActive()) {
            throw new ConflictException("matrícula já cancelada");
        }
        if (!learning.updateEnrollmentStatus(actorId, courseId, EnrollmentStatus.CANCELLED,
                EnrollmentStatus.ACTIVE)) {
            throw new ConflictException("matrícula já mudou de estado");
        }
    }

    @Override
    public List<EnrollmentView> listMyEnrollments(UUID actorId) {
        return learning.listEnrollmentsByUser(actorId).stream()
                .map(enrollment -> {
                    Course course = catalog.findCourseById(enrollment.courseId()).orElse(null);
                    long total = catalog.countLessonsByCourse(enrollment.courseId());
                    long done = learning.countCompletedLessons(actorId, enrollment.courseId());
                    double percent = total == 0 ? 0.0 : (done * 100.0) / total;
                    UUID lastLesson = learning.listProgressByUserAndCourse(actorId,
                                    enrollment.courseId()).stream()
                            .max((a, b) -> a.updatedAt().compareTo(b.updatedAt()))
                            .map(LessonProgress::lessonId)
                            .orElse(null);
                    return new EnrollmentView(enrollment,
                            course == null ? null : course.slug(),
                            course == null ? null : course.title(),
                            percent, lastLesson);
                })
                .toList();
    }

    @Override
    @Transactional
    public LessonProgress updateProgress(UUID actorId, UUID lessonId,
                                         UpdateProgressCommand command) {
        Lesson lesson = catalog.findLessonById(lessonId)
                .orElseThrow(() -> new NotFoundException("aula não encontrada"));
        Module module = catalog.findModuleById(lesson.moduleId())
                .orElseThrow(() -> new NotFoundException("módulo não encontrado"));
        UUID courseId = module.courseId();
        Enrollment enrollment = learning.findEnrollment(actorId, courseId)
                .filter(Enrollment::isActive)
                .orElseThrow(() -> new ForbiddenException("matrícula ativa necessária"));
        LessonProgress progress = new LessonProgress(actorId, lessonId, courseId,
                command.positionSeconds(), command.completed(), Instant.now());
        learning.upsertProgress(progress);
        if (command.completed() && !enrollment.isCompleted()) {
            long total = catalog.countLessonsByCourse(courseId);
            long done = learning.countCompletedLessons(actorId, courseId);
            if (total > 0 && done >= total) {
                Instant completedAt = Instant.now();
                learning.markEnrollmentCompleted(actorId, courseId, completedAt);
                outbox.publish(actorId, "enrollment", "education.course.completed.v1",
                        "{\"userId\":\"" + actorId + "\",\"courseId\":\"" + courseId
                                + "\",\"completedAt\":\"" + completedAt + "\"}");
                try {
                    certificates.issueForCompletion(actorId, courseId, completedAt);
                } catch (RuntimeException e) {
                    log.warn("falha ao emitir certificado para {} no curso {}: {}",
                            actorId, courseId, e.toString());
                }
            }
        }
        return progress;
    }

    @Override
    public LessonProgress getProgress(UUID actorId, UUID lessonId) {
        LessonProgress progress = learning.findProgress(actorId, lessonId)
                .orElseThrow(() -> new NotFoundException("progresso não encontrado"));
        if (!progress.userId().equals(actorId)) {
            throw new NotFoundException("progresso não encontrado");
        }
        return progress;
    }

    @Override
    @Transactional
    public Note createNote(UUID actorId, UUID lessonId, String content) {
        UUID courseId = courseIdOfLesson(lessonId);
        learning.findEnrollment(actorId, courseId)
                .filter(Enrollment::isActive)
                .orElseThrow(() -> new ForbiddenException("matrícula ativa necessária"));
        Note note = new Note(UUID.randomUUID(), actorId, lessonId, content,
                Instant.now(), Instant.now());
        learning.saveNote(note);
        return note;
    }

    @Override
    public List<Note> listMyNotes(UUID actorId) {
        return learning.listNotesByUser(actorId);
    }

    @Override
    @Transactional
    public Note updateNote(UUID actorId, UUID noteId, String content) {
        Note existing = learning.findNoteById(noteId)
                .filter(n -> n.userId().equals(actorId))
                .orElseThrow(() -> new NotFoundException("nota não encontrada"));
        Note updated = new Note(existing.id(), existing.userId(), existing.lessonId(), content,
                existing.createdAt(), Instant.now());
        if (!learning.updateNote(updated, actorId)) {
            throw new NotFoundException("nota não encontrada");
        }
        return updated;
    }

    @Override
    @Transactional
    public void deleteNote(UUID actorId, UUID noteId) {
        if (!learning.deleteNote(noteId, actorId)) {
            throw new NotFoundException("nota não encontrada");
        }
    }

    @Override
    @Transactional
    public void addBookmark(UUID actorId, UUID lessonId) {
        UUID courseId = courseIdOfLesson(lessonId);
        learning.findEnrollment(actorId, courseId)
                .filter(Enrollment::isActive)
                .orElseThrow(() -> new ForbiddenException("matrícula ativa necessária"));
        learning.saveBookmark(actorId, lessonId);
    }

    @Override
    @Transactional
    public void removeBookmark(UUID actorId, UUID lessonId) {
        learning.deleteBookmark(actorId, lessonId);
    }

    @Override
    public List<UUID> listMyBookmarks(UUID actorId) {
        return learning.listBookmarksByUser(actorId);
    }

    private UUID courseIdOfLesson(UUID lessonId) {
        Lesson lesson = catalog.findLessonById(lessonId)
                .orElseThrow(() -> new NotFoundException("aula não encontrada"));
        return catalog.findModuleById(lesson.moduleId())
                .orElseThrow(() -> new NotFoundException("módulo não encontrado"))
                .courseId();
    }
}

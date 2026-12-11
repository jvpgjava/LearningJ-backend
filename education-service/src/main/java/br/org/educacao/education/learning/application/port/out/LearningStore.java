package br.org.educacao.education.learning.application.port.out;

import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.learning.domain.model.LessonProgress;
import br.org.educacao.education.learning.domain.model.Note;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LearningStore {

    Optional<Enrollment> findEnrollment(UUID userId, UUID courseId);

    void saveEnrollment(Enrollment enrollment);

    boolean updateEnrollmentStatus(UUID userId, UUID courseId, EnrollmentStatus status,
                                   EnrollmentStatus expected);

    void markEnrollmentCompleted(UUID userId, UUID courseId, java.time.Instant completedAt);

    List<Enrollment> listEnrollmentsByUser(UUID userId);

    List<Enrollment> listEnrollmentsByCourse(UUID courseId);

    long countActiveEnrollments(UUID courseId);

    long countCompletedEnrollments(UUID courseId);

    void upsertProgress(LessonProgress progress);

    Optional<LessonProgress> findProgress(UUID userId, UUID lessonId);

    List<LessonProgress> listProgressByUserAndCourse(UUID userId, UUID courseId);

    long countCompletedLessons(UUID userId, UUID courseId);

    void saveNote(Note note);

    Optional<Note> findNoteById(UUID id);

    List<Note> listNotesByUser(UUID userId);

    boolean updateNote(Note note, UUID userId);

    boolean deleteNote(UUID id, UUID userId);

    void saveBookmark(UUID userId, UUID lessonId);

    void deleteBookmark(UUID userId, UUID lessonId);

    List<UUID> listBookmarksByUser(UUID userId);
}

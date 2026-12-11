package br.org.educacao.education.learning.application.port.in;

import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.LessonProgress;
import br.org.educacao.education.learning.domain.model.Note;
import java.util.List;
import java.util.UUID;

public interface LearningUseCase {

    record EnrollmentView(Enrollment enrollment, String courseSlug, String courseTitle,
                          double progressPercent, UUID lastLessonId) {
    }

    record UpdateProgressCommand(int positionSeconds, boolean completed) {
    }

    Enrollment enroll(UUID actorId, UUID courseId);

    void cancelEnrollment(UUID actorId, UUID courseId);

    List<EnrollmentView> listMyEnrollments(UUID actorId);

    LessonProgress updateProgress(UUID actorId, UUID lessonId, UpdateProgressCommand command);

    LessonProgress getProgress(UUID actorId, UUID lessonId);

    Note createNote(UUID actorId, UUID lessonId, String content);

    List<Note> listMyNotes(UUID actorId);

    Note updateNote(UUID actorId, UUID noteId, String content);

    void deleteNote(UUID actorId, UUID noteId);

    void addBookmark(UUID actorId, UUID lessonId);

    void removeBookmark(UUID actorId, UUID lessonId);

    List<UUID> listMyBookmarks(UUID actorId);
}

package br.org.educacao.education.adapters.in.web.v1.dto.response;

import br.org.educacao.education.learning.application.port.in.LearningUseCase.EnrollmentView;
import br.org.educacao.education.learning.domain.model.LessonProgress;
import br.org.educacao.education.learning.domain.model.Note;
import java.time.Instant;
import java.util.UUID;

public final class LearningResponses {

    private LearningResponses() {
    }

    public record EnrollmentResponse(UUID userId, UUID courseId, String courseSlug,
                                     String courseTitle, String status, Instant enrolledAt,
                                     Instant completedAt, double progressPercent,
                                     UUID lastLessonId) {

        public static EnrollmentResponse from(EnrollmentView view) {
            return new EnrollmentResponse(view.enrollment().userId(),
                    view.enrollment().courseId(), view.courseSlug(), view.courseTitle(),
                    view.enrollment().status().name(), view.enrollment().enrolledAt(),
                    view.enrollment().completedAt(), view.progressPercent(),
                    view.lastLessonId());
        }
    }

    public record ProgressResponse(UUID userId, UUID lessonId, UUID courseId,
                                   int positionSeconds, boolean completed, Instant updatedAt) {

        public static ProgressResponse from(LessonProgress progress) {
            return new ProgressResponse(progress.userId(), progress.lessonId(),
                    progress.courseId(), progress.positionSeconds(), progress.completed(),
                    progress.updatedAt());
        }
    }

    public record NoteResponse(UUID id, UUID lessonId, String content, Instant createdAt,
                               Instant updatedAt) {

        public static NoteResponse from(Note note) {
            return new NoteResponse(note.id(), note.lessonId(), note.content(),
                    note.createdAt(), note.updatedAt());
        }
    }
}

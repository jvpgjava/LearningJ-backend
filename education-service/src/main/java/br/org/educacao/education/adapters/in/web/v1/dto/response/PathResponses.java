package br.org.educacao.education.adapters.in.web.v1.dto.response;

import br.org.educacao.education.path.application.port.in.PathUseCase.PathProgress;
import br.org.educacao.education.path.domain.model.LearningPath;
import br.org.educacao.education.path.domain.model.PathCourse;
import br.org.educacao.education.path.domain.model.ProjectSubmission;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class PathResponses {

    private PathResponses() {
    }

    public record PathResponse(UUID id, String title, String description, UUID ownerId,
                               String status, Instant createdAt) {

        public static PathResponse from(LearningPath path) {
            return new PathResponse(path.id(), path.title(), path.description(),
                    path.ownerId(), path.status().name(), path.createdAt());
        }
    }

    public record PathCourseResponse(UUID courseId, int position, UUID prerequisiteCourseId) {

        public static PathCourseResponse from(PathCourse course) {
            return new PathCourseResponse(course.courseId(), course.position(),
                    course.prerequisiteCourseId());
        }
    }

    public record PathProgressResponse(UUID pathId, String title, double overallPercent,
                                       List<CourseProgressResponse> courses) {

        public record CourseProgressResponse(UUID courseId, String courseTitle,
                                             boolean enrolled, boolean completed,
                                             double progressPercent) {
        }

        public static PathProgressResponse from(PathProgress progress) {
            return new PathProgressResponse(progress.path().id(), progress.path().title(),
                    progress.overallPercent(),
                    progress.courses().stream()
                            .map(c -> new CourseProgressResponse(c.courseId(), c.courseTitle(),
                                    c.enrolled(), c.completed(), c.progressPercent()))
                            .toList());
        }
    }

    public record ProjectSubmissionResponse(UUID id, UUID pathId, UUID userId, String title,
                                            String description, String portfolioUrl,
                                            String status, String feedback,
                                            Instant submittedAt, Instant reviewedAt) {

        public static ProjectSubmissionResponse from(ProjectSubmission submission) {
            return new ProjectSubmissionResponse(submission.id(), submission.pathId(),
                    submission.userId(), submission.title(), submission.description(),
                    submission.portfolioUrl().value(), submission.status().name(),
                    submission.feedback(), submission.submittedAt(),
                    submission.reviewedAt());
        }
    }
}

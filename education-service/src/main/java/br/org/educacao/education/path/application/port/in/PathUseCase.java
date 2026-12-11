package br.org.educacao.education.path.application.port.in;

import br.org.educacao.education.path.domain.model.LearningPath;
import br.org.educacao.education.path.domain.model.PathCourse;
import br.org.educacao.education.path.domain.model.ProjectSubmission;
import java.util.List;
import java.util.UUID;

public interface PathUseCase {

    record CreatePathCommand(String title, String description) {
    }

    record AddCourseCommand(UUID courseId, UUID prerequisiteCourseId) {
    }

    record SubmitProjectCommand(String title, String description, String portfolioUrl) {
    }

    record PathCourseProgress(UUID courseId, String courseTitle, boolean enrolled,
                              boolean completed, double progressPercent) {
    }

    record PathProgress(LearningPath path, List<PathCourseProgress> courses,
                        double overallPercent) {
    }

    LearningPath createPath(UUID actorId, CreatePathCommand command);

    LearningPath updatePath(UUID actorId, UUID pathId, CreatePathCommand command);

    LearningPath publishPath(UUID actorId, UUID pathId);

    List<LearningPath> listPublishedPaths();

    LearningPath getPath(UUID actorId, UUID pathId);

    List<PathCourse> listPathCourses(UUID actorId, UUID pathId);

    PathCourse addCourse(UUID actorId, UUID pathId, AddCourseCommand command);

    void removeCourse(UUID actorId, UUID pathId, UUID courseId);

    PathProgress myPathProgress(UUID actorId, UUID pathId);

    ProjectSubmission submitProject(UUID actorId, UUID pathId,
                                    SubmitProjectCommand command);

    List<ProjectSubmission> listProjectSubmissions(UUID actorId, UUID pathId);

    ProjectSubmission reviewProject(UUID actorId, UUID pathId, UUID submissionId,
                                    String feedback);
}

package br.org.educacao.education.path.application.port.out;

import br.org.educacao.education.path.domain.model.LearningPath;
import br.org.educacao.education.path.domain.model.PathCourse;
import br.org.educacao.education.path.domain.model.ProjectSubmission;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PathStore {

    void savePath(LearningPath path);

    Optional<LearningPath> findPathById(UUID pathId);

    List<LearningPath> listPublishedPaths();

    void updatePath(LearningPath path);

    void savePathCourse(PathCourse pathCourse);

    List<PathCourse> listPathCourses(UUID pathId);

    boolean deletePathCourse(UUID pathId, UUID courseId);

    void saveProjectSubmission(ProjectSubmission submission);

    Optional<ProjectSubmission> findProjectSubmission(UUID submissionId);

    List<ProjectSubmission> listProjectSubmissionsByPath(UUID pathId);

    void updateProjectSubmission(ProjectSubmission submission);
}

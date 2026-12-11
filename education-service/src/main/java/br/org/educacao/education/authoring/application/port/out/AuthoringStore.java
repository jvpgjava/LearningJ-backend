package br.org.educacao.education.authoring.application.port.out;

import br.org.educacao.education.authoring.domain.model.Collaborator;
import br.org.educacao.education.authoring.domain.model.CourseRevision;
import br.org.educacao.education.authoring.domain.model.Review;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AuthoringStore {

    void saveCollaborator(Collaborator collaborator);

    Optional<Collaborator> findCollaborator(UUID courseId, UUID userId);

    List<Collaborator> listCollaborators(UUID courseId);

    boolean updateCollaborator(Collaborator collaborator);

    void deleteCollaborator(UUID courseId, UUID userId);

    boolean isCollaborator(UUID courseId, UUID userId);

    void saveReview(Review review);

    List<Review> listReviews(UUID courseId);

    Optional<Review> findLatestReview(UUID courseId);

    void saveRevision(CourseRevision revision);

    List<CourseRevision> listRevisions(UUID courseId);

    Optional<CourseRevision> findRevision(UUID courseId, int version);

    int nextRevisionVersion(UUID courseId);

    List<Course> listCoursesByStatus(CourseStatus status);

    List<Course> findDueScheduledCourses(Instant now);
}

package br.org.educacao.education.authoring.application.port.in;

import br.org.educacao.education.authoring.domain.model.Collaborator;
import br.org.educacao.education.authoring.domain.model.CourseRevision;
import br.org.educacao.education.authoring.domain.model.Review;
import br.org.educacao.education.authoring.domain.model.ReviewDecision;
import br.org.educacao.education.catalog.domain.model.Course;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AuthoringUseCase {

    record AddCollaboratorCommand(UUID userId, boolean canEdit, boolean canPublish) {
    }

    record UpdateCollaboratorCommand(boolean canEdit, boolean canPublish) {
    }

    record ReviewCommand(ReviewDecision decision, String comment) {
    }

    Collaborator addCollaborator(UUID actorId, UUID courseId, AddCollaboratorCommand command);

    Collaborator updateCollaborator(UUID actorId, UUID courseId, UUID userId,
                                    UpdateCollaboratorCommand command);

    void removeCollaborator(UUID actorId, UUID courseId, UUID userId);

    List<Collaborator> listCollaborators(UUID actorId, UUID courseId);

    Course submitReview(UUID actorId, UUID courseId);

    Review reviewCourse(UUID actorId, UUID courseId, ReviewCommand command);

    Course publishCourse(UUID actorId, UUID courseId);

    Course archiveCourse(UUID actorId, UUID courseId);

    Course schedulePublication(UUID actorId, UUID courseId, Instant publishAt);

    List<CourseRevision> listRevisions(UUID actorId, UUID courseId);

    Course restoreRevision(UUID actorId, UUID courseId, int version);

    List<Course> listReviewQueue(UUID actorId);

    void publishDueCourses();
}

package br.org.educacao.education.adapters.in.web.v1.dto.response;

import br.org.educacao.education.authoring.domain.model.Collaborator;
import br.org.educacao.education.authoring.domain.model.CourseRevision;
import br.org.educacao.education.authoring.domain.model.Review;
import br.org.educacao.education.catalog.domain.model.Lesson;
import br.org.educacao.education.catalog.domain.model.LessonBlock;
import br.org.educacao.education.catalog.domain.model.Module;
import java.time.Instant;
import java.util.UUID;

public final class AuthoringResponses {

    private AuthoringResponses() {
    }

    public record CollaboratorResponse(UUID courseId, UUID userId, boolean canEdit,
                                       boolean canPublish) {

        public static CollaboratorResponse from(Collaborator collaborator) {
            return new CollaboratorResponse(collaborator.courseId(), collaborator.userId(),
                    collaborator.canEdit(), collaborator.canPublish());
        }
    }

    public record ReviewResponse(UUID id, UUID courseId, UUID reviewerId, String decision,
                                 String comment, Instant createdAt) {

        public static ReviewResponse from(Review review) {
            return new ReviewResponse(review.id(), review.courseId(), review.reviewerId(),
                    review.decision().name(), review.comment(), review.createdAt());
        }
    }

    public record RevisionResponse(UUID id, UUID courseId, int version, String title,
                                   String description, String level, Integer workloadHours,
                                   String coverUrl, UUID createdBy, Instant createdAt) {

        public static RevisionResponse from(CourseRevision revision) {
            return new RevisionResponse(revision.id(), revision.courseId(), revision.version(),
                    revision.title(), revision.description(),
                    revision.level() == null ? null : revision.level().name(),
                    revision.workloadHours(), revision.coverUrl(), revision.createdBy(),
                    revision.createdAt());
        }
    }

    public record ModuleResponse(UUID id, UUID courseId, String title, int position,
                                 int version) {

        public static ModuleResponse from(Module module) {
            return new ModuleResponse(module.id(), module.courseId(), module.title(),
                    module.position(), module.version());
        }
    }

    public record LessonResponse(UUID id, UUID moduleId, String title, int position,
                                 String kind, int version) {

        public static LessonResponse from(Lesson lesson) {
            return new LessonResponse(lesson.id(), lesson.moduleId(), lesson.title(),
                    lesson.position(), lesson.kind().name(), lesson.version());
        }
    }

    public record BlockResponse(UUID id, UUID lessonId, String kind, String content,
                                int position) {

        public static BlockResponse from(LessonBlock block) {
            return new BlockResponse(block.id(), block.lessonId(), block.kind().name(),
                    block.content(), block.position());
        }
    }
}

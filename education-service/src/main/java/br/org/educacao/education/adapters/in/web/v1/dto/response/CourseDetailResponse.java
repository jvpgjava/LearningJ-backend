package br.org.educacao.education.adapters.in.web.v1.dto.response;

import br.org.educacao.education.catalog.application.query.CourseDetail;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.Tag;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CourseDetailResponse(UUID id, String slug, String title, String description,
                                   String level, Integer workloadHours, String coverUrl,
                                   String categorySlug, UUID ownerId, String status, int version,
                                   List<String> objectives, List<UUID> prerequisites,
                                   List<TagResponse> tags, List<ModuleResponse> modules,
                                   Instant scheduledAt) {

    public static CourseDetailResponse from(CourseDetail detail) {
        Course course = detail.course();
        return new CourseDetailResponse(course.id(), course.slug(), course.title(),
                course.description(), course.level().name(), course.workloadHours(),
                course.coverUrl(), detail.categorySlug(), course.ownerId(),
                course.status().name(), course.version(), detail.objectives(),
                detail.prerequisites(),
                detail.tags().stream().map(TagResponse::from).toList(),
                detail.modules().stream().map(ModuleResponse::from).toList(),
                detail.scheduledAt());
    }

    public record TagResponse(UUID id, String slug, String name) {

        public static TagResponse from(Tag tag) {
            return new TagResponse(tag.id(), tag.slug(), tag.name());
        }
    }

    public record ModuleResponse(UUID id, String title, int position, int version,
                                 List<LessonResponse> lessons) {

        public static ModuleResponse from(CourseDetail.ModuleWithLessons module) {
            return new ModuleResponse(module.module().id(), module.module().title(),
                    module.module().position(), module.module().version(),
                    module.lessons().stream().map(LessonResponse::from).toList());
        }
    }

    public record LessonResponse(UUID id, String title, int position, String kind, int version,
                                 List<BlockResponse> blocks) {

        public static LessonResponse from(CourseDetail.LessonWithBlocks lesson) {
            return new LessonResponse(lesson.lesson().id(), lesson.lesson().title(),
                    lesson.lesson().position(), lesson.lesson().kind().name(),
                    lesson.lesson().version(),
                    lesson.blocks().stream().map(BlockResponse::from).toList());
        }
    }

    public record BlockResponse(UUID id, String kind, String content, int position) {

        public static BlockResponse from(br.org.educacao.education.catalog.domain.model.LessonBlock block) {
            return new BlockResponse(block.id(), block.kind().name(), block.content(),
                    block.position());
        }
    }
}

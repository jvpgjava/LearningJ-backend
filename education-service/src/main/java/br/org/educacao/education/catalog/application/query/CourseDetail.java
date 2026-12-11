package br.org.educacao.education.catalog.application.query;

import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.Lesson;
import br.org.educacao.education.catalog.domain.model.LessonBlock;
import br.org.educacao.education.catalog.domain.model.Module;
import br.org.educacao.education.catalog.domain.model.Tag;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CourseDetail(Course course, String categorySlug, List<String> objectives,
                           List<UUID> prerequisites, List<Tag> tags,
                           List<ModuleWithLessons> modules, Instant scheduledAt) {

    public record ModuleWithLessons(Module module, List<LessonWithBlocks> lessons) {
    }

    public record LessonWithBlocks(Lesson lesson, List<LessonBlock> blocks) {
    }
}

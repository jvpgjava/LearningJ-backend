package br.org.educacao.education.catalog.application.usecase;

import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.query.CourseDetail;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.Lesson;
import br.org.educacao.education.catalog.domain.model.Module;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class CourseDetailAssembler {

    private final CatalogStore catalog;

    public CourseDetailAssembler(CatalogStore catalog) {
        this.catalog = catalog;
    }

    public CourseDetail assemble(Course course, java.time.Instant scheduledAt) {
        List<CourseDetail.ModuleWithLessons> modules = catalog.listModulesByCourse(course.id())
                .stream()
                .map(this::assembleModule)
                .toList();
        return new CourseDetail(course, catalog.findCategorySlug(course.id()).orElse(null),
                catalog.listObjectives(course.id()),
                catalog.listPrerequisites(course.id()), catalog.listTagsOfCourse(course.id()),
                modules, scheduledAt);
    }

    private CourseDetail.ModuleWithLessons assembleModule(Module module) {
        List<CourseDetail.LessonWithBlocks> lessons = catalog.listLessonsByModule(module.id())
                .stream()
                .map(this::assembleLesson)
                .toList();
        return new CourseDetail.ModuleWithLessons(module, lessons);
    }

    private CourseDetail.LessonWithBlocks assembleLesson(Lesson lesson) {
        return new CourseDetail.LessonWithBlocks(lesson,
                catalog.listBlocksByLesson(lesson.id()));
    }
}

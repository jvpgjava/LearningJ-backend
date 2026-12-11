package br.org.educacao.education.catalog.application.port.in;

import br.org.educacao.education.catalog.application.query.CourseDetail;
import br.org.educacao.education.catalog.domain.model.BlockKind;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseLevel;
import br.org.educacao.education.catalog.domain.model.Lesson;
import br.org.educacao.education.catalog.domain.model.LessonBlock;
import br.org.educacao.education.catalog.domain.model.LessonKind;
import br.org.educacao.education.catalog.domain.model.Module;
import java.util.List;
import java.util.UUID;

public interface CreatorCourseUseCase {

    record CreateCourseCommand(String slug, String title, String description, CourseLevel level,
                               Integer workloadHours, String coverUrl, String categorySlug,
                               List<String> tagSlugs, List<String> objectives,
                               List<UUID> prerequisiteIds) {
    }

    record UpdateCourseCommand(String title, String description, CourseLevel level,
                               Integer workloadHours, String coverUrl, String categorySlug,
                               List<String> tagSlugs, List<String> objectives,
                               List<UUID> prerequisiteIds, int expectedVersion) {
    }

    record CreateModuleCommand(String title, int position) {
    }

    record UpdateModuleCommand(String title, int position, int expectedVersion) {
    }

    record CreateLessonCommand(String title, int position, LessonKind kind) {
    }

    record UpdateLessonCommand(String title, int position, LessonKind kind, int expectedVersion) {
    }

    record CreateBlockCommand(BlockKind kind, String content, int position) {
    }

    record UpdateBlockCommand(BlockKind kind, String content, int position) {
    }

    Course createCourse(UUID actorId, CreateCourseCommand command);

    List<Course> listOwnCourses(UUID actorId);

    CourseDetail getOwnCourse(UUID actorId, UUID courseId);

    Course updateCourse(UUID actorId, UUID courseId, UpdateCourseCommand command);

    Module addModule(UUID actorId, UUID courseId, CreateModuleCommand command);

    Module updateModule(UUID actorId, UUID courseId, UUID moduleId, UpdateModuleCommand command);

    void deleteModule(UUID actorId, UUID courseId, UUID moduleId);

    Lesson addLesson(UUID actorId, UUID courseId, UUID moduleId, CreateLessonCommand command);

    Lesson updateLesson(UUID actorId, UUID courseId, UUID moduleId, UUID lessonId,
                        UpdateLessonCommand command);

    void deleteLesson(UUID actorId, UUID courseId, UUID moduleId, UUID lessonId);

    LessonBlock addBlock(UUID actorId, UUID courseId, UUID moduleId, UUID lessonId,
                         CreateBlockCommand command);

    LessonBlock updateBlock(UUID actorId, UUID courseId, UUID moduleId, UUID lessonId,
                            UUID blockId, UpdateBlockCommand command);

    void deleteBlock(UUID actorId, UUID courseId, UUID moduleId, UUID lessonId, UUID blockId);
}

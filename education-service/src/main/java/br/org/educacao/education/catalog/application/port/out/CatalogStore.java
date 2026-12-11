package br.org.educacao.education.catalog.application.port.out;

import br.org.educacao.education.catalog.application.query.CatalogFilter;
import br.org.educacao.education.catalog.application.query.PageResult;
import br.org.educacao.education.catalog.domain.model.Category;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.Lesson;
import br.org.educacao.education.catalog.domain.model.LessonBlock;
import br.org.educacao.education.catalog.domain.model.Module;
import br.org.educacao.education.catalog.domain.model.Tag;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CatalogStore {

    void saveCourse(Course course);

    Optional<Course> findCourseById(UUID id);

    Optional<Course> findCourseBySlug(String slug);

    boolean slugExists(String slug);

    PageResult<Course> listPublishedCourses(CatalogFilter filter, int page, int size);

    List<Course> listCoursesByOwnerOrCollaborator(UUID userId);

    boolean updateCourse(Course course, int expectedVersion);

    void updateCourseStatus(UUID courseId, String status, int newVersion);

    void updateCourseScheduledAt(UUID courseId, Instant scheduledAt);

    Optional<Instant> findScheduledAt(UUID courseId);

    List<Category> listCategories();

    Optional<Category> findCategoryBySlug(String slug);

    void saveCategory(Category category);

    List<Tag> listTags();

    Optional<Tag> findTagBySlug(String slug);

    void saveTag(Tag tag);

    void setCourseTags(UUID courseId, List<UUID> tagIds);

    void setCourseCategory(UUID courseId, String categorySlug);

    Optional<String> findCategorySlug(UUID courseId);

    List<Tag> listTagsOfCourse(UUID courseId);

    void setCourseObjectives(UUID courseId, List<String> objectives);

    List<String> listObjectives(UUID courseId);

    void setCoursePrerequisites(UUID courseId, List<UUID> prerequisiteIds);

    List<UUID> listPrerequisites(UUID courseId);

    void saveModule(Module module);

    Optional<Module> findModuleById(UUID id);

    List<Module> listModulesByCourse(UUID courseId);

    boolean updateModule(Module module, int expectedVersion);

    void deleteModule(UUID id);

    int nextModulePosition(UUID courseId);

    void saveLesson(Lesson lesson);

    Optional<Lesson> findLessonById(UUID id);

    List<Lesson> listLessonsByModule(UUID moduleId);

    boolean updateLesson(Lesson lesson, int expectedVersion);

    void deleteLesson(UUID id);

    int nextLessonPosition(UUID moduleId);

    int countLessonsByCourse(UUID courseId);

    void saveBlock(LessonBlock block);

    Optional<LessonBlock> findBlockById(UUID id);

    List<LessonBlock> listBlocksByLesson(UUID lessonId);

    boolean updateBlock(LessonBlock block);

    void deleteBlock(UUID id);

    int nextBlockPosition(UUID lessonId);
}

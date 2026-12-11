package br.org.educacao.education.catalog.adapters.out.persistence;

import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.query.CatalogFilter;
import br.org.educacao.education.catalog.application.query.PageResult;
import br.org.educacao.education.catalog.domain.model.Category;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseLevel;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.catalog.domain.model.Lesson;
import br.org.educacao.education.catalog.domain.model.LessonBlock;
import br.org.educacao.education.catalog.domain.model.LessonKind;
import br.org.educacao.education.catalog.domain.model.BlockKind;
import br.org.educacao.education.catalog.domain.model.Module;
import br.org.educacao.education.catalog.domain.model.Tag;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcCatalogStore implements CatalogStore {

    private static final RowMapper<Course> COURSE_MAPPER = (rs, n) -> new Course(
            uuid(rs, "id"), rs.getString("slug"), rs.getString("title"),
            rs.getString("description"),
            rs.getString("level") == null ? CourseLevel.ALL
                    : CourseLevel.valueOf(rs.getString("level")),
            (Integer) rs.getObject("workload_hours"),
            rs.getString("cover_url"), uuid(rs, "owner_id"),
            CourseStatus.valueOf(rs.getString("status")), rs.getInt("version"));

    private static final RowMapper<Module> MODULE_MAPPER = (rs, n) -> new Module(
            uuid(rs, "id"), uuid(rs, "course_id"), rs.getString("title"),
            rs.getInt("position"), rs.getInt("version"));

    private static final RowMapper<Lesson> LESSON_MAPPER = (rs, n) -> new Lesson(
            uuid(rs, "id"), uuid(rs, "module_id"), rs.getString("title"),
            rs.getInt("position"), LessonKind.valueOf(rs.getString("kind")),
            rs.getInt("version"));

    private static final RowMapper<LessonBlock> BLOCK_MAPPER = (rs, n) -> new LessonBlock(
            uuid(rs, "id"), uuid(rs, "lesson_id"), BlockKind.valueOf(rs.getString("kind")),
            rs.getString("content"), rs.getInt("position"));

    private final JdbcTemplate jdbc;

    public JdbcCatalogStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void saveCourse(Course course) {
        jdbc.update("""
                INSERT INTO courses (id, slug, title, description, level, workload_hours,
                    cover_url, owner_id, status, version, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, now(), now())
                """,
                course.id(), course.slug(), course.title(), course.description(),
                course.level().name(), course.workloadHours(), course.coverUrl(),
                course.ownerId(), course.status().name(), course.version());
    }

    @Override
    public Optional<Course> findCourseById(UUID id) {
        return jdbc.query("SELECT * FROM courses WHERE id = ?", COURSE_MAPPER, id)
                .stream().findFirst();
    }

    @Override
    public Optional<Course> findCourseBySlug(String slug) {
        return jdbc.query("SELECT * FROM courses WHERE slug = ?", COURSE_MAPPER, slug)
                .stream().findFirst();
    }

    @Override
    public boolean slugExists(String slug) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM courses WHERE slug = ?", Integer.class, slug);
        return count != null && count > 0;
    }

    @Override
    public PageResult<Course> listPublishedCourses(CatalogFilter filter, int page, int size) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder("WHERE status = 'PUBLISHED'");
        if (filter.query() != null && !filter.query().isBlank()) {
            where.append(" AND (title ILIKE ? OR description ILIKE ?)");
            args.add("%" + filter.query() + "%");
            args.add("%" + filter.query() + "%");
        }
        if (filter.categorySlug() != null && !filter.categorySlug().isBlank()) {
            where.append(" AND category_slug = ?");
            args.add(filter.categorySlug());
        }
        if (filter.level() != null) {
            where.append(" AND level = ?");
            args.add(filter.level().name());
        }
        if (filter.tagSlug() != null && !filter.tagSlug().isBlank()) {
            where.append(" AND EXISTS (SELECT 1 FROM course_tags ct JOIN tags t ON t.id = ct.tag_id"
                    + " WHERE ct.course_id = courses.id AND t.slug = ?)");
            args.add(filter.tagSlug());
        }
        String sort = switch (filter.sort() == null ? "createdAt" : filter.sort()) {
            case "title" -> "title ASC";
            case "workloadHours" -> "workload_hours ASC NULLS LAST";
            default -> "created_at DESC";
        };
        Integer total = jdbc.queryForObject(
                "SELECT count(*) FROM courses " + where, Integer.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add(page * size);
        List<Course> items = jdbc.query(
                "SELECT * FROM courses " + where + " ORDER BY " + sort + " LIMIT ? OFFSET ?",
                COURSE_MAPPER, pageArgs.toArray());
        return new PageResult<>(items, total == null ? 0 : total, page, size);
    }

    @Override
    public List<Course> listCoursesByOwnerOrCollaborator(UUID userId) {
        return jdbc.query("""
                SELECT DISTINCT c.* FROM courses c
                LEFT JOIN course_collaborators cc ON cc.course_id = c.id AND cc.user_id = ?
                WHERE c.owner_id = ? OR cc.user_id = ?
                ORDER BY c.created_at DESC
                """, COURSE_MAPPER, userId, userId, userId);
    }

    @Override
    public boolean updateCourse(Course course, int expectedVersion) {
        return jdbc.update("""
                UPDATE courses SET title = ?, description = ?, level = ?, workload_hours = ?,
                    cover_url = ?, version = ?, updated_at = now()
                WHERE id = ? AND version = ?
                """,
                course.title(), course.description(), course.level().name(),
                course.workloadHours(), course.coverUrl(), course.version(),
                course.id(), expectedVersion) == 1;
    }

    @Override
    public void updateCourseStatus(UUID courseId, String status, int newVersion) {
        jdbc.update("""
                UPDATE courses SET status = ?, version = ?, updated_at = now()
                WHERE id = ? AND version = ?
                """, status, newVersion, courseId, newVersion - 1);
    }

    @Override
    public void updateCourseScheduledAt(UUID courseId, Instant scheduledAt) {
        jdbc.update("UPDATE courses SET scheduled_at = ?, updated_at = now() WHERE id = ?",
                scheduledAt == null ? null : Timestamp.from(scheduledAt), courseId);
    }

    @Override
    public Optional<Instant> findScheduledAt(UUID courseId) {
        return jdbc.query("SELECT scheduled_at FROM courses WHERE id = ?",
                        (rs, n) -> {
                            Timestamp ts = rs.getTimestamp("scheduled_at");
                            return ts == null ? null : ts.toInstant();
                        }, courseId)
                .stream().findFirst().flatMap(Optional::ofNullable);
    }

    @Override
    public List<Category> listCategories() {
        return jdbc.query("SELECT * FROM categories ORDER BY name",
                (rs, n) -> new Category(uuid(rs, "id"), rs.getString("slug"),
                        rs.getString("name")));
    }

    @Override
    public Optional<Category> findCategoryBySlug(String slug) {
        return jdbc.query("SELECT * FROM categories WHERE slug = ?",
                        (rs, n) -> new Category(uuid(rs, "id"), rs.getString("slug"),
                                rs.getString("name")), slug)
                .stream().findFirst();
    }

    @Override
    public void saveCategory(Category category) {
        jdbc.update("INSERT INTO categories (id, slug, name) VALUES (?, ?, ?) "
                        + "ON CONFLICT (slug) DO NOTHING",
                category.id(), category.slug(), category.name());
    }

    @Override
    public List<Tag> listTags() {
        return jdbc.query("SELECT * FROM tags ORDER BY name",
                (rs, n) -> new Tag(uuid(rs, "id"), rs.getString("slug"), rs.getString("name")));
    }

    @Override
    public Optional<Tag> findTagBySlug(String slug) {
        return jdbc.query("SELECT * FROM tags WHERE slug = ?",
                        (rs, n) -> new Tag(uuid(rs, "id"), rs.getString("slug"),
                                rs.getString("name")), slug)
                .stream().findFirst();
    }

    @Override
    public void saveTag(Tag tag) {
        jdbc.update("INSERT INTO tags (id, slug, name) VALUES (?, ?, ?) "
                        + "ON CONFLICT (slug) DO NOTHING",
                tag.id(), tag.slug(), tag.name());
    }

    @Override
    public void setCourseTags(UUID courseId, List<UUID> tagIds) {
        jdbc.update("DELETE FROM course_tags WHERE course_id = ?", courseId);
        for (UUID tagId : tagIds) {
            jdbc.update("INSERT INTO course_tags (course_id, tag_id) VALUES (?, ?)",
                    courseId, tagId);
        }
    }

    @Override
    public List<Tag> listTagsOfCourse(UUID courseId) {
        return jdbc.query("""
                SELECT t.* FROM tags t JOIN course_tags ct ON ct.tag_id = t.id
                WHERE ct.course_id = ? ORDER BY t.name
                """, (rs, n) -> new Tag(uuid(rs, "id"), rs.getString("slug"),
                        rs.getString("name")), courseId);
    }

    @Override
    public void setCourseCategory(UUID courseId, String categorySlug) {
        jdbc.update("UPDATE courses SET category_slug = ?, updated_at = now() WHERE id = ?",
                categorySlug, courseId);
    }

    @Override
    public Optional<String> findCategorySlug(UUID courseId) {
        return jdbc.query("SELECT category_slug FROM courses WHERE id = ?",
                        (rs, n) -> rs.getString("category_slug"), courseId)
                .stream().findFirst().flatMap(Optional::ofNullable);
    }

    @Override
    public void setCourseObjectives(UUID courseId, List<String> objectives) {
        jdbc.update("DELETE FROM course_objectives WHERE course_id = ?", courseId);
        for (int i = 0; i < objectives.size(); i++) {
            jdbc.update("INSERT INTO course_objectives (course_id, position, objective)"
                    + " VALUES (?, ?, ?)", courseId, i, objectives.get(i));
        }
    }

    @Override
    public List<String> listObjectives(UUID courseId) {
        return jdbc.query("SELECT objective FROM course_objectives WHERE course_id = ?"
                        + " ORDER BY position",
                (rs, n) -> rs.getString("objective"), courseId);
    }

    @Override
    public void setCoursePrerequisites(UUID courseId, List<UUID> prerequisiteIds) {
        jdbc.update("DELETE FROM course_prerequisites WHERE course_id = ?", courseId);
        for (UUID prerequisiteId : prerequisiteIds) {
            jdbc.update("INSERT INTO course_prerequisites (course_id, prerequisite_course_id)"
                    + " VALUES (?, ?)", courseId, prerequisiteId);
        }
    }

    @Override
    public List<UUID> listPrerequisites(UUID courseId) {
        return jdbc.query("SELECT prerequisite_course_id FROM course_prerequisites"
                        + " WHERE course_id = ?",
                (rs, n) -> uuid(rs, "prerequisite_course_id"), courseId);
    }

    @Override
    public void saveModule(Module module) {
        jdbc.update("INSERT INTO modules (id, course_id, title, position, version, created_at,"
                        + " updated_at) VALUES (?, ?, ?, ?, ?, now(), now())",
                module.id(), module.courseId(), module.title(), module.position(),
                module.version());
    }

    @Override
    public Optional<Module> findModuleById(UUID id) {
        return jdbc.query("SELECT * FROM modules WHERE id = ?", MODULE_MAPPER, id)
                .stream().findFirst();
    }

    @Override
    public List<Module> listModulesByCourse(UUID courseId) {
        return jdbc.query("SELECT * FROM modules WHERE course_id = ? ORDER BY position, id",
                MODULE_MAPPER, courseId);
    }

    @Override
    public boolean updateModule(Module module, int expectedVersion) {
        return jdbc.update("UPDATE modules SET title = ?, position = ?, version = ?,"
                        + " updated_at = now() WHERE id = ? AND version = ?",
                module.title(), module.position(), module.version(), module.id(),
                expectedVersion) == 1;
    }

    @Override
    public void deleteModule(UUID id) {
        jdbc.update("DELETE FROM modules WHERE id = ?", id);
    }

    @Override
    public int nextModulePosition(UUID courseId) {
        Integer max = jdbc.queryForObject(
                "SELECT coalesce(max(position), -1) FROM modules WHERE course_id = ?",
                Integer.class, courseId);
        return (max == null ? -1 : max) + 1;
    }

    @Override
    public void saveLesson(Lesson lesson) {
        jdbc.update("INSERT INTO lessons (id, module_id, title, position, kind, version,"
                        + " created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, now(), now())",
                lesson.id(), lesson.moduleId(), lesson.title(), lesson.position(),
                lesson.kind().name(), lesson.version());
    }

    @Override
    public Optional<Lesson> findLessonById(UUID id) {
        return jdbc.query("SELECT * FROM lessons WHERE id = ?", LESSON_MAPPER, id)
                .stream().findFirst();
    }

    @Override
    public List<Lesson> listLessonsByModule(UUID moduleId) {
        return jdbc.query("SELECT * FROM lessons WHERE module_id = ? ORDER BY position, id",
                LESSON_MAPPER, moduleId);
    }

    @Override
    public boolean updateLesson(Lesson lesson, int expectedVersion) {
        return jdbc.update("UPDATE lessons SET title = ?, position = ?, kind = ?, version = ?,"
                        + " updated_at = now() WHERE id = ? AND version = ?",
                lesson.title(), lesson.position(), lesson.kind().name(), lesson.version(),
                lesson.id(), expectedVersion) == 1;
    }

    @Override
    public void deleteLesson(UUID id) {
        jdbc.update("DELETE FROM lessons WHERE id = ?", id);
    }

    @Override
    public int nextLessonPosition(UUID moduleId) {
        Integer max = jdbc.queryForObject(
                "SELECT coalesce(max(position), -1) FROM lessons WHERE module_id = ?",
                Integer.class, moduleId);
        return (max == null ? -1 : max) + 1;
    }

    @Override
    public int countLessonsByCourse(UUID courseId) {
        Integer count = jdbc.queryForObject("""
                SELECT count(*) FROM lessons l
                JOIN modules m ON m.id = l.module_id WHERE m.course_id = ?
                """, Integer.class, courseId);
        return count == null ? 0 : count;
    }

    @Override
    public void saveBlock(LessonBlock block) {
        jdbc.update("INSERT INTO lesson_blocks (id, lesson_id, kind, content, position)"
                        + " VALUES (?, ?, ?, ?, ?)",
                block.id(), block.lessonId(), block.kind().name(), block.content(),
                block.position());
    }

    @Override
    public Optional<LessonBlock> findBlockById(UUID id) {
        return jdbc.query("SELECT * FROM lesson_blocks WHERE id = ?", BLOCK_MAPPER, id)
                .stream().findFirst();
    }

    @Override
    public List<LessonBlock> listBlocksByLesson(UUID lessonId) {
        return jdbc.query("SELECT * FROM lesson_blocks WHERE lesson_id = ? ORDER BY position, id",
                BLOCK_MAPPER, lessonId);
    }

    @Override
    public boolean updateBlock(LessonBlock block) {
        return jdbc.update("UPDATE lesson_blocks SET kind = ?, content = ?, position = ?"
                        + " WHERE id = ?",
                block.kind().name(), block.content(), block.position(), block.id()) == 1;
    }

    @Override
    public void deleteBlock(UUID id) {
        jdbc.update("DELETE FROM lesson_blocks WHERE id = ?", id);
    }

    @Override
    public int nextBlockPosition(UUID lessonId) {
        Integer max = jdbc.queryForObject(
                "SELECT coalesce(max(position), -1) FROM lesson_blocks WHERE lesson_id = ?",
                Integer.class, lessonId);
        return (max == null ? -1 : max) + 1;
    }

    private static UUID uuid(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        if (value == null) {
            return null;
        }
        if (value instanceof UUID uuid) {
            return uuid;
        }
        return UUID.fromString(value.toString());
    }
}

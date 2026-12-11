package br.org.educacao.education.catalog.adapters.out.persistence;

import static br.org.educacao.education.JdbcTestFixture.courseRow;
import static br.org.educacao.education.JdbcTestFixture.noRows;
import static br.org.educacao.education.JdbcTestFixture.oneRow;
import static br.org.educacao.education.JdbcTestFixture.row;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.education.catalog.application.query.CatalogFilter;
import br.org.educacao.education.catalog.domain.model.Category;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseLevel;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.catalog.domain.model.Lesson;
import br.org.educacao.education.catalog.domain.model.LessonBlock;
import br.org.educacao.education.catalog.domain.model.BlockKind;
import br.org.educacao.education.catalog.domain.model.LessonKind;
import br.org.educacao.education.catalog.domain.model.Module;
import br.org.educacao.education.catalog.domain.model.Tag;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

@ExtendWith(MockitoExtension.class)
class JdbcCatalogStoreTest {

    @Mock
    JdbcTemplate jdbc;

    private JdbcCatalogStore store() {
        return new JdbcCatalogStore(jdbc);
    }

    private final UUID courseId = UUID.randomUUID();

    @Test
    void saveEFindCourse() {
        var store = store();
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(courseRow(courseId, "java-basico", "PUBLISHED")));
        Course course = new Course(courseId, "java-basico", "Java Básico",
                "desc", CourseLevel.BEGINNER, 10, null, UUID.randomUUID(),
                CourseStatus.PUBLISHED, 1);
        store.saveCourse(course);
        verify(jdbc).update(anyString(), any(Object[].class));
        assertEquals("java-basico", store.findCourseById(courseId).orElseThrow().slug());
        assertEquals("java-basico", store.findCourseBySlug("java-basico").orElseThrow().slug());
    }

    @Test
    void findCourseAusenteRetornaVazio() {
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(noRows());
        assertTrue(store().findCourseById(courseId).isEmpty());
    }

    @Test
    void slugExists() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(1);
        assertTrue(store().slugExists("java-basico"));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(0);
        assertFalse(store().slugExists("outro"));
    }

    @Test
    void listarPublicadosComFiltrosEOrdenacao() {
        var store = store();
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(1);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(courseRow(courseId, "java-basico", "PUBLISHED")));
        var filter = new CatalogFilter("java", "programacao", "java", CourseLevel.BEGINNER,
                "title");
        var page = store.listPublishedCourses(filter, 0, 20);
        assertEquals(1, page.total());
        assertEquals(1, page.items().size());
        var byWorkload = store.listPublishedCourses(
                new CatalogFilter(null, null, null, null, "workloadHours"), 0, 20);
        assertEquals(1, byWorkload.items().size());
        var byDefault = store.listPublishedCourses(
                new CatalogFilter(null, null, null, null, null), 0, 20);
        assertEquals(1, byDefault.items().size());
    }

    @Test
    void listarPropriosEAtualizarCurso() {
        var store = store();
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(courseRow(courseId, "java-basico", "DRAFT")));
        assertEquals(1, store.listCoursesByOwnerOrCollaborator(UUID.randomUUID()).size());
        Course course = new Course(courseId, "java-basico", "Java 2", null, CourseLevel.ALL,
                null, null, UUID.randomUUID(), CourseStatus.DRAFT, 2);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        assertTrue(store.updateCourse(course, 1));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(0);
        assertFalse(store.updateCourse(course, 1));
        store.updateCourseStatus(courseId, "PUBLISHED", 2);
        store.updateCourseScheduledAt(courseId, Instant.now());
        store.updateCourseScheduledAt(courseId, null);
    }

    @Test
    void findScheduledAt() {
        var store = store();
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(Map.of("scheduled_at",
                        Instant.parse("2026-12-20T10:00:00Z"))));
        assertTrue(store.findScheduledAt(courseId).isPresent());
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(noRows());
        assertTrue(store.findScheduledAt(courseId).isEmpty());
    }

    @Test
    void categoriasETags() {
        var store = store();
        when(jdbc.query(anyString(), any(RowMapper.class)))
                .thenAnswer(oneRow(Map.of("id", UUID.randomUUID(), "slug", "programacao",
                        "name", "Programação")));
        assertEquals(1, store.listCategories().size());
        assertEquals(1, store.listTags().size());
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(Map.of("id", UUID.randomUUID(), "slug", "programacao",
                        "name", "Programação")));
        assertTrue(store.findCategoryBySlug("programacao").isPresent());
        assertTrue(store.findTagBySlug("java").isPresent());
        store.saveCategory(new Category(UUID.randomUUID(), "dados", "Dados"));
        store.saveTag(new Tag(UUID.randomUUID(), "java", "Java"));
        store.setCourseTags(courseId, List.of(UUID.randomUUID()));
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(Map.of("id", UUID.randomUUID(), "slug", "java",
                        "name", "Java")));
        assertEquals(1, store.listTagsOfCourse(courseId).size());
        store.setCourseCategory(courseId, "programacao");
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(Map.of("category_slug", "programacao")));
        assertEquals(Optional.of("programacao"), store.findCategorySlug(courseId));
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(noRows());
        assertEquals(Optional.empty(), store.findCategorySlug(courseId));
    }

    @Test
    void objetivosEPrerequisitos() {
        var store = store();
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(Map.of("objective", "aprender Java")));
        store.setCourseObjectives(courseId, List.of("aprender Java"));
        assertEquals(List.of("aprender Java"), store.listObjectives(courseId));
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(Map.of("prerequisite_course_id", UUID.randomUUID())));
        store.setCoursePrerequisites(courseId, List.of(UUID.randomUUID()));
        assertEquals(1, store.listPrerequisites(courseId).size());
    }

    @Test
    void modulos() {
        var store = store();
        UUID moduleId = UUID.randomUUID();
        Map<String, Object> moduleRow = Map.of("id", moduleId, "course_id", courseId,
                "title", "M1", "position", 0, "version", 1);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(moduleRow));
        store.saveModule(new Module(moduleId, courseId, "M1", 0, 1));
        assertTrue(store.findModuleById(moduleId).isPresent());
        assertEquals(1, store.listModulesByCourse(courseId).size());
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        assertTrue(store.updateModule(new Module(moduleId, courseId, "M1b", 1, 2), 1));
        store.deleteModule(moduleId);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(2);
        assertEquals(3, store.nextModulePosition(courseId));
    }

    @Test
    void aulasEBlocos() {
        var store = store();
        UUID moduleId = UUID.randomUUID();
        UUID lessonId = UUID.randomUUID();
        UUID blockId = UUID.randomUUID();
        Map<String, Object> lessonRow = Map.of("id", lessonId, "module_id", moduleId,
                "title", "L1", "position", 0, "kind", "TEXT", "version", 1);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(lessonRow));
        store.saveLesson(new Lesson(lessonId, moduleId, "L1", 0, LessonKind.TEXT, 1));
        assertTrue(store.findLessonById(lessonId).isPresent());
        assertEquals(1, store.listLessonsByModule(moduleId).size());
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        assertTrue(store.updateLesson(
                new Lesson(lessonId, moduleId, "L1b", 1, LessonKind.VIDEO, 2), 1));
        store.deleteLesson(lessonId);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(0);
        assertEquals(1, store.nextLessonPosition(moduleId));
        assertEquals(0, store.countLessonsByCourse(courseId));
        Map<String, Object> blockRow = Map.of("id", blockId, "lesson_id", lessonId,
                "kind", "MARKDOWN", "content", "oi", "position", 0);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(blockRow));
        store.saveBlock(new LessonBlock(blockId, lessonId, BlockKind.MARKDOWN, "oi", 0));
        assertTrue(store.findBlockById(blockId).isPresent());
        assertEquals(1, store.listBlocksByLesson(lessonId).size());
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        assertTrue(store.updateBlock(new LessonBlock(blockId, lessonId, BlockKind.TEXT,
                "novo", 0)));
        store.deleteBlock(blockId);
        assertEquals(1, store.nextBlockPosition(lessonId));
    }
}

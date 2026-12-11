package br.org.educacao.education.path.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import br.org.educacao.education.path.domain.model.LearningPath;
import br.org.educacao.education.path.domain.model.PathCourse;
import br.org.educacao.education.path.domain.model.PathStatus;
import br.org.educacao.education.path.domain.model.PortfolioUrl;
import br.org.educacao.education.path.domain.model.ProjectSubmission;
import br.org.educacao.education.path.domain.model.SubmissionStatus;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

@ExtendWith(MockitoExtension.class)
class JdbcPathStoreTest {

    @Mock
    JdbcTemplate jdbc;

    private JdbcPathStore store() {
        return new JdbcPathStore(jdbc);
    }

    private final UUID userId = UUID.randomUUID();
    private final UUID pathId = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-12-11T10:00:00Z");

    @Test
    void trilhasCursosEProjetos() {
        var store = store();
        Map<String, Object> pathRow = Map.of("id", pathId, "title", "Trilha Java",
                "description", "do zero", "owner_id", userId, "status", "PUBLISHED",
                "created_at", now);
        Map<String, Object> pathCourseRow = new HashMap<>();
        pathCourseRow.put("path_id", pathId);
        pathCourseRow.put("course_id", courseId);
        pathCourseRow.put("position", 0);
        pathCourseRow.put("prerequisite_course_id", null);
        Map<String, Object> submissionRow = new HashMap<>();
        UUID submissionId = UUID.randomUUID();
        submissionRow.put("id", submissionId);
        submissionRow.put("path_id", pathId);
        submissionRow.put("user_id", userId);
        submissionRow.put("title", "Projeto");
        submissionRow.put("description", null);
        submissionRow.put("portfolio_url", "https://github.com/jvpgjava/projeto");
        submissionRow.put("status", "SUBMITTED");
        submissionRow.put("feedback", null);
        submissionRow.put("submitted_at", now);
        submissionRow.put("reviewed_at", null);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(inv -> {
                    String sql = inv.getArgument(0);
                    RowMapper<?> mapper = inv.getArgument(1);
                    Map<String, Object> row = sql.contains("path_courses")
                            ? pathCourseRow
                            : sql.contains("project_submissions") ? submissionRow : pathRow;
                    return java.util.List.of(mapper.mapRow(
                            br.org.educacao.education.JdbcTestFixture.row(row), 0));
                });
        when(jdbc.query(anyString(), any(RowMapper.class)))
                .thenAnswer(inv -> {
                    RowMapper<?> mapper = inv.getArgument(1);
                    return java.util.List.of(mapper.mapRow(
                            br.org.educacao.education.JdbcTestFixture.row(pathRow), 0));
                });
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        store.savePath(new LearningPath(pathId, "Trilha Java", "do zero", userId,
                PathStatus.PUBLISHED, now));
        assertTrue(store.findPathById(pathId).isPresent());
        assertEquals(1, store.listPublishedPaths().size());
        store.savePathCourse(new PathCourse(pathId, courseId, 0, null));
        assertEquals(1, store.listPathCourses(pathId).size());
        assertTrue(store.deletePathCourse(pathId, courseId));
        store.saveProjectSubmission(new ProjectSubmission(submissionId, pathId, userId,
                "Projeto", null, new PortfolioUrl("https://github.com/jvpgjava/projeto"),
                SubmissionStatus.SUBMITTED, null, now, null));
        assertTrue(store.findProjectSubmission(submissionId).isPresent());
        assertEquals(1, store.listProjectSubmissionsByPath(pathId).size());
    }
}

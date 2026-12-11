package br.org.educacao.education.authoring.adapters.out.persistence;

import static br.org.educacao.education.JdbcTestFixture.courseRow;
import static br.org.educacao.education.JdbcTestFixture.noRows;
import static br.org.educacao.education.JdbcTestFixture.oneRow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import br.org.educacao.education.authoring.domain.model.Collaborator;
import br.org.educacao.education.authoring.domain.model.CourseRevision;
import br.org.educacao.education.authoring.domain.model.Review;
import br.org.educacao.education.authoring.domain.model.ReviewDecision;
import br.org.educacao.education.catalog.domain.model.CourseLevel;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

@ExtendWith(MockitoExtension.class)
class JdbcAuthoringStoreTest {

    @Mock
    JdbcTemplate jdbc;

    private JdbcAuthoringStore store() {
        return new JdbcAuthoringStore(jdbc);
    }

    private final UUID courseId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-12-11T10:00:00Z");

    @Test
    void colaboradores() {
        var store = store();
        Map<String, Object> row = Map.of("course_id", courseId, "user_id", userId,
                "can_edit", true, "can_publish", false);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(row));
        store.saveCollaborator(new Collaborator(courseId, userId, true, false));
        assertTrue(store.findCollaborator(courseId, userId).isPresent());
        assertEquals(1, store.listCollaborators(courseId).size());
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        assertTrue(store.updateCollaborator(new Collaborator(courseId, userId, true, true)));
        store.deleteCollaborator(courseId, userId);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(1);
        assertTrue(store.isCollaborator(courseId, userId));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(0);
        assertFalse(store.isCollaborator(courseId, userId));
    }

    @Test
    void revisoesEAvaliacoes() {
        var store = store();
        Map<String, Object> reviewRow = Map.of("id", UUID.randomUUID(), "course_id", courseId,
                "reviewer_id", userId, "decision", "APPROVE", "created_at", now);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(reviewRow));
        store.saveReview(new Review(UUID.randomUUID(), courseId, userId,
                ReviewDecision.APPROVE, "ok", now));
        assertEquals(1, store.listReviews(courseId).size());
        assertTrue(store.findLatestReview(courseId).isPresent());
        Map<String, Object> revisionRow = Map.of("id", UUID.randomUUID(),
                "course_id", courseId, "version", 1, "title", "Java",
                "level", "BEGINNER", "created_by", userId, "created_at", now);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(revisionRow));
        store.saveRevision(new CourseRevision(UUID.randomUUID(), courseId, 1, "Java", null,
                CourseLevel.BEGINNER, 10, null, userId, now));
        assertEquals(1, store.listRevisions(courseId).size());
        assertTrue(store.findRevision(courseId, 1).isPresent());
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(2);
        assertEquals(3, store.nextRevisionVersion(courseId));
    }

    @Test
    void cursosPorStatusEAgendados() {
        var store = store();
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(courseRow(courseId, "java-basico", "IN_REVIEW")));
        assertEquals(1, store.listCoursesByStatus(
                br.org.educacao.education.catalog.domain.model.CourseStatus.IN_REVIEW).size());
        assertEquals(1, store.findDueScheduledCourses(now).size());
    }
}

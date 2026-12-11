package br.org.educacao.education.learning.adapters.out.persistence;

import static br.org.educacao.education.JdbcTestFixture.noRows;
import static br.org.educacao.education.JdbcTestFixture.oneRow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.learning.domain.model.LessonProgress;
import br.org.educacao.education.learning.domain.model.Note;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

@ExtendWith(MockitoExtension.class)
class JdbcLearningStoreTest {

    @Mock
    JdbcTemplate jdbc;

    private JdbcLearningStore store() {
        return new JdbcLearningStore(jdbc);
    }

    private final UUID userId = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();
    private final UUID lessonId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-12-11T10:00:00Z");

    @Test
    void matriculas() {
        var store = store();
        Map<String, Object> row = Map.of("user_id", userId, "course_id", courseId,
                "status", "ACTIVE", "enrolled_at", now);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(row));
        store.saveEnrollment(new Enrollment(userId, courseId, EnrollmentStatus.ACTIVE, now,
                null));
        assertTrue(store.findEnrollment(userId, courseId).isPresent());
        assertEquals(1, store.listEnrollmentsByUser(userId).size());
        assertEquals(1, store.listEnrollmentsByCourse(courseId).size());
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        assertTrue(store.updateEnrollmentStatus(userId, courseId, EnrollmentStatus.CANCELLED,
                EnrollmentStatus.ACTIVE));
        store.markEnrollmentCompleted(userId, courseId, now);
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenReturn(2L);
        assertEquals(2, store.countActiveEnrollments(courseId));
        assertEquals(2, store.countCompletedEnrollments(courseId));
    }

    @Test
    void progresso() {
        var store = store();
        Map<String, Object> row = Map.of("user_id", userId, "lesson_id", lessonId,
                "course_id", courseId, "position_seconds", 30, "completed", true,
                "updated_at", now);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(row));
        store.upsertProgress(new LessonProgress(userId, lessonId, courseId, 30, true, now));
        assertTrue(store.findProgress(userId, lessonId).isPresent());
        assertEquals(1, store.listProgressByUserAndCourse(userId, courseId).size());
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenReturn(1L);
        assertEquals(1, store.countCompletedLessons(userId, courseId));
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(noRows());
        assertTrue(store.findProgress(userId, lessonId).isEmpty());
    }

    @Test
    void notasEFavoritos() {
        var store = store();
        UUID noteId = UUID.randomUUID();
        Map<String, Object> row = Map.of("id", noteId, "user_id", userId, "lesson_id", lessonId,
                "content", "anotação", "created_at", now, "updated_at", now);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(row));
        store.saveNote(new Note(noteId, userId, lessonId, "anotação", now, now));
        assertTrue(store.findNoteById(noteId).isPresent());
        assertEquals(1, store.listNotesByUser(userId).size());
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        assertTrue(store.updateNote(new Note(noteId, userId, lessonId, "nova", now, now),
                userId));
        assertTrue(store.deleteNote(noteId, userId));
        store.saveBookmark(userId, lessonId);
        store.deleteBookmark(userId, lessonId);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(oneRow(Map.of("lesson_id", lessonId)));
        assertEquals(List.of(lessonId), store.listBookmarksByUser(userId));
    }
}

package br.org.educacao.education.learning.adapters.out.persistence;

import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.learning.domain.model.LessonProgress;
import br.org.educacao.education.learning.domain.model.Note;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcLearningStore implements LearningStore {

    private static final RowMapper<Enrollment> ENROLLMENT_MAPPER = (rs, n) -> new Enrollment(
            uuid(rs, "user_id"), uuid(rs, "course_id"),
            EnrollmentStatus.valueOf(rs.getString("status")),
            instant(rs, "enrolled_at"), instant(rs, "completed_at"));

    private static final RowMapper<LessonProgress> PROGRESS_MAPPER = (rs, n) ->
            new LessonProgress(uuid(rs, "user_id"), uuid(rs, "lesson_id"),
                    uuid(rs, "course_id"), rs.getInt("position_seconds"),
                    rs.getBoolean("completed"), instant(rs, "updated_at"));

    private static final RowMapper<Note> NOTE_MAPPER = (rs, n) -> new Note(
            uuid(rs, "id"), uuid(rs, "user_id"), uuid(rs, "lesson_id"),
            rs.getString("content"), instant(rs, "created_at"), instant(rs, "updated_at"));

    private final JdbcTemplate jdbc;

    public JdbcLearningStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Enrollment> findEnrollment(UUID userId, UUID courseId) {
        return jdbc.query("SELECT * FROM enrollments WHERE user_id = ? AND course_id = ?",
                        ENROLLMENT_MAPPER, userId, courseId)
                .stream().findFirst();
    }

    @Override
    public void saveEnrollment(Enrollment enrollment) {
        jdbc.update("""
                INSERT INTO enrollments (user_id, course_id, status, enrolled_at, completed_at)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (user_id, course_id) DO UPDATE
                    SET status = EXCLUDED.status, enrolled_at = EXCLUDED.enrolled_at,
                        completed_at = EXCLUDED.completed_at
                """,
                enrollment.userId(), enrollment.courseId(), enrollment.status().name(),
                Timestamp.from(enrollment.enrolledAt()),
                enrollment.completedAt() == null ? null
                        : Timestamp.from(enrollment.completedAt()));
    }

    @Override
    public boolean updateEnrollmentStatus(UUID userId, UUID courseId, EnrollmentStatus status,
                                          EnrollmentStatus expected) {
        return jdbc.update("UPDATE enrollments SET status = ? WHERE user_id = ? AND course_id = ?"
                        + " AND status = ?",
                status.name(), userId, courseId, expected.name()) == 1;
    }

    @Override
    public void markEnrollmentCompleted(UUID userId, UUID courseId, Instant completedAt) {
        jdbc.update("UPDATE enrollments SET status = 'ACTIVE', completed_at = ?"
                        + " WHERE user_id = ? AND course_id = ? AND completed_at IS NULL",
                Timestamp.from(completedAt), userId, courseId);
    }

    @Override
    public List<Enrollment> listEnrollmentsByUser(UUID userId) {
        return jdbc.query("SELECT * FROM enrollments WHERE user_id = ? ORDER BY enrolled_at DESC",
                ENROLLMENT_MAPPER, userId);
    }

    @Override
    public List<Enrollment> listEnrollmentsByCourse(UUID courseId) {
        return jdbc.query("SELECT * FROM enrollments WHERE course_id = ? ORDER BY enrolled_at",
                ENROLLMENT_MAPPER, courseId);
    }

    @Override
    public long countActiveEnrollments(UUID courseId) {
        Long count = jdbc.queryForObject(
                "SELECT count(*) FROM enrollments WHERE course_id = ? AND status = 'ACTIVE'",
                Long.class, courseId);
        return count == null ? 0 : count;
    }

    @Override
    public long countCompletedEnrollments(UUID courseId) {
        Long count = jdbc.queryForObject(
                "SELECT count(*) FROM enrollments WHERE course_id = ?"
                        + " AND completed_at IS NOT NULL",
                Long.class, courseId);
        return count == null ? 0 : count;
    }

    @Override
    public void upsertProgress(LessonProgress progress) {
        jdbc.update("""
                INSERT INTO lesson_progress (user_id, lesson_id, course_id, position_seconds,
                    completed, updated_at) VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (user_id, lesson_id) DO UPDATE
                    SET position_seconds = EXCLUDED.position_seconds,
                        completed = EXCLUDED.completed, updated_at = EXCLUDED.updated_at
                """,
                progress.userId(), progress.lessonId(), progress.courseId(),
                progress.positionSeconds(), progress.completed(),
                Timestamp.from(progress.updatedAt()));
    }

    @Override
    public Optional<LessonProgress> findProgress(UUID userId, UUID lessonId) {
        return jdbc.query("SELECT * FROM lesson_progress WHERE user_id = ? AND lesson_id = ?",
                        PROGRESS_MAPPER, userId, lessonId)
                .stream().findFirst();
    }

    @Override
    public List<LessonProgress> listProgressByUserAndCourse(UUID userId, UUID courseId) {
        return jdbc.query("SELECT * FROM lesson_progress WHERE user_id = ? AND course_id = ?"
                        + " ORDER BY updated_at",
                PROGRESS_MAPPER, userId, courseId);
    }

    @Override
    public long countCompletedLessons(UUID userId, UUID courseId) {
        Long count = jdbc.queryForObject(
                "SELECT count(*) FROM lesson_progress WHERE user_id = ? AND course_id = ?"
                        + " AND completed = true",
                Long.class, userId, courseId);
        return count == null ? 0 : count;
    }

    @Override
    public void saveNote(Note note) {
        jdbc.update("INSERT INTO notes (id, user_id, lesson_id, content, created_at, updated_at)"
                        + " VALUES (?, ?, ?, ?, ?, ?)",
                note.id(), note.userId(), note.lessonId(), note.content(),
                Timestamp.from(note.createdAt()), Timestamp.from(note.updatedAt()));
    }

    @Override
    public Optional<Note> findNoteById(UUID id) {
        return jdbc.query("SELECT * FROM notes WHERE id = ?", NOTE_MAPPER, id)
                .stream().findFirst();
    }

    @Override
    public List<Note> listNotesByUser(UUID userId) {
        return jdbc.query("SELECT * FROM notes WHERE user_id = ? ORDER BY updated_at DESC",
                NOTE_MAPPER, userId);
    }

    @Override
    public boolean updateNote(Note note, UUID userId) {
        return jdbc.update("UPDATE notes SET content = ?, updated_at = ?"
                        + " WHERE id = ? AND user_id = ?",
                note.content(), Timestamp.from(note.updatedAt()), note.id(), userId) == 1;
    }

    @Override
    public boolean deleteNote(UUID id, UUID userId) {
        return jdbc.update("DELETE FROM notes WHERE id = ? AND user_id = ?", id, userId) == 1;
    }

    @Override
    public void saveBookmark(UUID userId, UUID lessonId) {
        jdbc.update("INSERT INTO bookmarks (user_id, lesson_id, created_at) VALUES (?, ?, now())"
                        + " ON CONFLICT (user_id, lesson_id) DO NOTHING",
                userId, lessonId);
    }

    @Override
    public void deleteBookmark(UUID userId, UUID lessonId) {
        jdbc.update("DELETE FROM bookmarks WHERE user_id = ? AND lesson_id = ?",
                userId, lessonId);
    }

    @Override
    public List<UUID> listBookmarksByUser(UUID userId) {
        return jdbc.query("SELECT lesson_id FROM bookmarks WHERE user_id = ? ORDER BY created_at",
                (rs, n) -> uuid(rs, "lesson_id"), userId);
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

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toInstant();
    }
}

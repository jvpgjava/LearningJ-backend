package br.org.educacao.education.authoring.adapters.out.persistence;

import br.org.educacao.education.authoring.application.port.out.AuthoringStore;
import br.org.educacao.education.authoring.domain.model.Collaborator;
import br.org.educacao.education.authoring.domain.model.CourseRevision;
import br.org.educacao.education.authoring.domain.model.Review;
import br.org.educacao.education.authoring.domain.model.ReviewDecision;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseLevel;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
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
public class JdbcAuthoringStore implements AuthoringStore {

    private static final RowMapper<Collaborator> COLLABORATOR_MAPPER = (rs, n) ->
            new Collaborator(uuid(rs, "course_id"), uuid(rs, "user_id"),
                    rs.getBoolean("can_edit"), rs.getBoolean("can_publish"));

    private static final RowMapper<Review> REVIEW_MAPPER = (rs, n) ->
            new Review(uuid(rs, "id"), uuid(rs, "course_id"), uuid(rs, "reviewer_id"),
                    ReviewDecision.valueOf(rs.getString("decision")), rs.getString("comment"),
                    instant(rs, "created_at"));

    private static final RowMapper<CourseRevision> REVISION_MAPPER = (rs, n) ->
            new CourseRevision(uuid(rs, "id"), uuid(rs, "course_id"), rs.getInt("version"),
                    rs.getString("title"), rs.getString("description"),
                    rs.getString("level") == null ? CourseLevel.ALL
                            : CourseLevel.valueOf(rs.getString("level")),
                    (Integer) rs.getObject("workload_hours"), rs.getString("cover_url"),
                    uuid(rs, "created_by"), instant(rs, "created_at"));

    private static final RowMapper<Course> COURSE_MAPPER = (rs, n) -> new Course(
            uuid(rs, "id"), rs.getString("slug"), rs.getString("title"),
            rs.getString("description"),
            rs.getString("level") == null ? CourseLevel.ALL
                    : CourseLevel.valueOf(rs.getString("level")),
            (Integer) rs.getObject("workload_hours"),
            rs.getString("cover_url"), uuid(rs, "owner_id"),
            CourseStatus.valueOf(rs.getString("status")), rs.getInt("version"));

    private final JdbcTemplate jdbc;

    public JdbcAuthoringStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void saveCollaborator(Collaborator collaborator) {
        jdbc.update("""
                INSERT INTO course_collaborators (course_id, user_id, can_edit, can_publish,
                    created_at) VALUES (?, ?, ?, ?, now())
                ON CONFLICT (course_id, user_id) DO UPDATE
                    SET can_edit = EXCLUDED.can_edit, can_publish = EXCLUDED.can_publish
                """,
                collaborator.courseId(), collaborator.userId(), collaborator.canEdit(),
                collaborator.canPublish());
    }

    @Override
    public Optional<Collaborator> findCollaborator(UUID courseId, UUID userId) {
        return jdbc.query("SELECT * FROM course_collaborators WHERE course_id = ? AND user_id = ?",
                        COLLABORATOR_MAPPER, courseId, userId)
                .stream().findFirst();
    }

    @Override
    public List<Collaborator> listCollaborators(UUID courseId) {
        return jdbc.query("SELECT * FROM course_collaborators WHERE course_id = ?",
                COLLABORATOR_MAPPER, courseId);
    }

    @Override
    public boolean updateCollaborator(Collaborator collaborator) {
        return jdbc.update("UPDATE course_collaborators SET can_edit = ?, can_publish = ?"
                        + " WHERE course_id = ? AND user_id = ?",
                collaborator.canEdit(), collaborator.canPublish(), collaborator.courseId(),
                collaborator.userId()) == 1;
    }

    @Override
    public void deleteCollaborator(UUID courseId, UUID userId) {
        jdbc.update("DELETE FROM course_collaborators WHERE course_id = ? AND user_id = ?",
                courseId, userId);
    }

    @Override
    public boolean isCollaborator(UUID courseId, UUID userId) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM course_collaborators WHERE course_id = ? AND user_id = ?",
                Integer.class, courseId, userId);
        return count != null && count > 0;
    }

    @Override
    public void saveReview(Review review) {
        jdbc.update("INSERT INTO reviews (id, course_id, reviewer_id, decision, comment,"
                        + " created_at) VALUES (?, ?, ?, ?, ?, ?)",
                review.id(), review.courseId(), review.reviewerId(),
                review.decision().name(), review.comment(), Timestamp.from(review.createdAt()));
    }

    @Override
    public List<Review> listReviews(UUID courseId) {
        return jdbc.query("SELECT * FROM reviews WHERE course_id = ? ORDER BY created_at DESC",
                REVIEW_MAPPER, courseId);
    }

    @Override
    public Optional<Review> findLatestReview(UUID courseId) {
        return jdbc.query("SELECT * FROM reviews WHERE course_id = ? ORDER BY created_at DESC"
                        + " LIMIT 1", REVIEW_MAPPER, courseId)
                .stream().findFirst();
    }

    @Override
    public void saveRevision(CourseRevision revision) {
        jdbc.update("""
                INSERT INTO course_revisions (id, course_id, version, title, description, level,
                    workload_hours, cover_url, created_by, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                revision.id(), revision.courseId(), revision.version(), revision.title(),
                revision.description(),
                revision.level() == null ? null : revision.level().name(),
                revision.workloadHours(), revision.coverUrl(), revision.createdBy(),
                Timestamp.from(revision.createdAt()));
    }

    @Override
    public List<CourseRevision> listRevisions(UUID courseId) {
        return jdbc.query("SELECT * FROM course_revisions WHERE course_id = ?"
                        + " ORDER BY version DESC", REVISION_MAPPER, courseId);
    }

    @Override
    public Optional<CourseRevision> findRevision(UUID courseId, int version) {
        return jdbc.query("SELECT * FROM course_revisions WHERE course_id = ? AND version = ?",
                        REVISION_MAPPER, courseId, version)
                .stream().findFirst();
    }

    @Override
    public int nextRevisionVersion(UUID courseId) {
        Integer max = jdbc.queryForObject(
                "SELECT coalesce(max(version), 0) FROM course_revisions WHERE course_id = ?",
                Integer.class, courseId);
        return (max == null ? 0 : max) + 1;
    }

    @Override
    public List<Course> listCoursesByStatus(CourseStatus status) {
        return jdbc.query("SELECT * FROM courses WHERE status = ? ORDER BY updated_at DESC",
                COURSE_MAPPER, status.name());
    }

    @Override
    public List<Course> findDueScheduledCourses(Instant now) {
        return jdbc.query("SELECT * FROM courses WHERE status = 'APPROVED'"
                        + " AND scheduled_at IS NOT NULL AND scheduled_at <= ?",
                COURSE_MAPPER, Timestamp.from(now));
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

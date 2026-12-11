package br.org.educacao.education.path.adapters.out.persistence;

import br.org.educacao.education.path.application.port.out.PathStore;
import br.org.educacao.education.path.domain.model.LearningPath;
import br.org.educacao.education.path.domain.model.PathCourse;
import br.org.educacao.education.path.domain.model.PathStatus;
import br.org.educacao.education.path.domain.model.PortfolioUrl;
import br.org.educacao.education.path.domain.model.ProjectSubmission;
import br.org.educacao.education.path.domain.model.SubmissionStatus;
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
public class JdbcPathStore implements PathStore {

    private static final RowMapper<LearningPath> PATH_MAPPER = (rs, n) -> new LearningPath(
            uuid(rs, "id"), rs.getString("title"), rs.getString("description"),
            uuid(rs, "owner_id"), PathStatus.valueOf(rs.getString("status")),
            instant(rs, "created_at"));

    private static final RowMapper<PathCourse> PATH_COURSE_MAPPER = (rs, n) ->
            new PathCourse(uuid(rs, "path_id"), uuid(rs, "course_id"),
                    rs.getInt("position"), uuid(rs, "prerequisite_course_id"));

    private static final RowMapper<ProjectSubmission> SUBMISSION_MAPPER = (rs, n) ->
            new ProjectSubmission(uuid(rs, "id"), uuid(rs, "path_id"), uuid(rs, "user_id"),
                    rs.getString("title"), rs.getString("description"),
                    new PortfolioUrl(rs.getString("portfolio_url")),
                    SubmissionStatus.valueOf(rs.getString("status")),
                    rs.getString("feedback"), instant(rs, "submitted_at"),
                    instant(rs, "reviewed_at"));

    private final JdbcTemplate jdbc;

    public JdbcPathStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void savePath(LearningPath path) {
        jdbc.update("""
                INSERT INTO learning_paths (id, title, description, owner_id, status, created_at,
                    updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                path.id(), path.title(), path.description(), path.ownerId(),
                path.status().name(), Timestamp.from(path.createdAt()),
                Timestamp.from(path.createdAt()));
    }

    @Override
    public Optional<LearningPath> findPathById(UUID pathId) {
        return jdbc.query("SELECT * FROM learning_paths WHERE id = ?", PATH_MAPPER, pathId)
                .stream().findFirst();
    }

    @Override
    public List<LearningPath> listPublishedPaths() {
        return jdbc.query("SELECT * FROM learning_paths WHERE status = 'PUBLISHED'"
                        + " ORDER BY created_at DESC",
                PATH_MAPPER);
    }

    @Override
    public void updatePath(LearningPath path) {
        jdbc.update("UPDATE learning_paths SET title = ?, description = ?, status = ?,"
                        + " updated_at = now() WHERE id = ?",
                path.title(), path.description(), path.status().name(), path.id());
    }

    @Override
    public void savePathCourse(PathCourse pathCourse) {
        jdbc.update("""
                INSERT INTO path_courses (path_id, course_id, position, prerequisite_course_id)
                VALUES (?, ?, ?, ?)
                """,
                pathCourse.pathId(), pathCourse.courseId(), pathCourse.position(),
                pathCourse.prerequisiteCourseId());
    }

    @Override
    public List<PathCourse> listPathCourses(UUID pathId) {
        return jdbc.query("SELECT * FROM path_courses WHERE path_id = ? ORDER BY position",
                PATH_COURSE_MAPPER, pathId);
    }

    @Override
    public boolean deletePathCourse(UUID pathId, UUID courseId) {
        return jdbc.update("DELETE FROM path_courses WHERE path_id = ? AND course_id = ?",
                pathId, courseId) == 1;
    }

    @Override
    public void saveProjectSubmission(ProjectSubmission submission) {
        jdbc.update("""
                INSERT INTO project_submissions (id, path_id, user_id, title, description,
                    portfolio_url, status, feedback, submitted_at, reviewed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                submission.id(), submission.pathId(), submission.userId(), submission.title(),
                submission.description(), submission.portfolioUrl().value(),
                submission.status().name(), submission.feedback(),
                Timestamp.from(submission.submittedAt()),
                submission.reviewedAt() == null ? null
                        : Timestamp.from(submission.reviewedAt()));
    }

    @Override
    public Optional<ProjectSubmission> findProjectSubmission(UUID submissionId) {
        return jdbc.query("SELECT * FROM project_submissions WHERE id = ?",
                        SUBMISSION_MAPPER, submissionId)
                .stream().findFirst();
    }

    @Override
    public List<ProjectSubmission> listProjectSubmissionsByPath(UUID pathId) {
        return jdbc.query("SELECT * FROM project_submissions WHERE path_id = ?"
                        + " ORDER BY submitted_at DESC",
                SUBMISSION_MAPPER, pathId);
    }

    @Override
    public void updateProjectSubmission(ProjectSubmission submission) {
        jdbc.update("UPDATE project_submissions SET status = ?, feedback = ?,"
                        + " reviewed_at = ? WHERE id = ?",
                submission.status().name(), submission.feedback(),
                submission.reviewedAt() == null ? null
                        : Timestamp.from(submission.reviewedAt()),
                submission.id());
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

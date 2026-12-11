package br.org.educacao.education.assessment.adapters.out.persistence;

import br.org.educacao.education.assessment.application.port.out.AssessmentStore;
import br.org.educacao.education.assessment.domain.model.AnswerOption;
import br.org.educacao.education.assessment.domain.model.Attempt;
import br.org.educacao.education.assessment.domain.model.AttemptAnswer;
import br.org.educacao.education.assessment.domain.model.AttemptStatus;
import br.org.educacao.education.assessment.domain.model.FeedbackPolicy;
import br.org.educacao.education.assessment.domain.model.Grade;
import br.org.educacao.education.assessment.domain.model.Question;
import br.org.educacao.education.assessment.domain.model.QuestionType;
import br.org.educacao.education.assessment.domain.model.QuestionVersion;
import br.org.educacao.education.assessment.domain.model.Quiz;
import br.org.educacao.education.assessment.domain.model.QuizQuestion;
import br.org.educacao.education.assessment.domain.model.QuizStatus;
import br.org.educacao.education.assessment.domain.model.Rubric;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAssessmentStore implements AssessmentStore {

    private static final RowMapper<Question> QUESTION_MAPPER = (rs, n) -> new Question(
            uuid(rs, "id"), uuid(rs, "course_id"), rs.getString("title"),
            QuestionType.valueOf(rs.getString("type")), rs.getInt("current_version"),
            uuid(rs, "created_by"), instant(rs, "created_at"));

    private static final RowMapper<AnswerOption> OPTION_MAPPER = (rs, n) -> new AnswerOption(
            uuid(rs, "id"), rs.getString("text"), rs.getBoolean("correct"),
            rs.getInt("position"));

    private static final RowMapper<Quiz> QUIZ_MAPPER = (rs, n) -> new Quiz(
            uuid(rs, "id"), uuid(rs, "course_id"), rs.getString("title"),
            rs.getString("description"), rs.getDouble("passing_score"),
            (Integer) rs.getObject("duration_minutes"),
            (Integer) rs.getObject("max_attempts"),
            FeedbackPolicy.valueOf(rs.getString("feedback_policy")),
            QuizStatus.valueOf(rs.getString("status")), uuid(rs, "created_by"),
            instant(rs, "created_at"));

    private static final RowMapper<QuizQuestion> QUIZ_QUESTION_MAPPER = (rs, n) ->
            new QuizQuestion(uuid(rs, "quiz_id"), uuid(rs, "question_id"),
                    uuid(rs, "question_version_id"), rs.getInt("position"),
                    rs.getDouble("points"));

    private static final RowMapper<AttemptAnswer> ANSWER_MAPPER = (rs, n) ->
            new AttemptAnswer(uuid(rs, "attempt_id"), uuid(rs, "question_id"),
                    uuid(rs, "question_version_id"),
                    splitUuids(rs.getString("selected_option_ids")),
                    rs.getString("answer_text"),
                    (Double) rs.getObject("auto_score"),
                    (Double) rs.getObject("manual_score"), rs.getString("feedback"));

    private final JdbcTemplate jdbc;

    public JdbcAssessmentStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void saveQuestion(Question question) {
        jdbc.update("""
                INSERT INTO questions (id, course_id, title, type, current_version, created_by,
                    created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                question.id(), question.courseId(), question.title(),
                question.type().name(), question.currentVersion(), question.createdBy(),
                Timestamp.from(question.createdAt()), Timestamp.from(question.createdAt()));
    }

    @Override
    public Optional<Question> findQuestionById(UUID questionId) {
        return jdbc.query("SELECT * FROM questions WHERE id = ?", QUESTION_MAPPER, questionId)
                .stream().findFirst();
    }

    @Override
    public List<Question> listQuestionsByCourse(UUID courseId) {
        return jdbc.query("SELECT * FROM questions WHERE course_id = ? ORDER BY created_at",
                QUESTION_MAPPER, courseId);
    }

    @Override
    public void updateQuestionVersion(UUID questionId, int currentVersion) {
        jdbc.update("UPDATE questions SET current_version = ?, updated_at = now() WHERE id = ?",
                currentVersion, questionId);
    }

    @Override
    public void saveQuestionVersion(QuestionVersion version) {
        jdbc.update("""
                INSERT INTO question_versions (id, question_id, version, statement, created_at)
                VALUES (?, ?, ?, ?, ?)
                """,
                version.id(), version.questionId(), version.version(), version.statement(),
                Timestamp.from(version.createdAt()));
        for (AnswerOption option : version.options()) {
            jdbc.update("""
                    INSERT INTO answer_options (id, question_version_id, text, correct, position)
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    option.id(), version.id(), option.text(), option.correct(),
                    option.position());
        }
    }

    @Override
    public Optional<QuestionVersion> findQuestionVersion(UUID versionId) {
        List<QuestionVersion> found = jdbc.query(
                "SELECT * FROM question_versions WHERE id = ?",
                (rs, n) -> mapVersion(rs), versionId);
        return found.stream().findFirst();
    }

    @Override
    public Optional<QuestionVersion> findQuestionVersion(UUID questionId, int version) {
        List<QuestionVersion> found = jdbc.query(
                "SELECT * FROM question_versions WHERE question_id = ? AND version = ?",
                (rs, n) -> mapVersion(rs), questionId, version);
        return found.stream().findFirst();
    }

    private QuestionVersion mapVersion(ResultSet rs) throws SQLException {
        UUID id = uuid(rs, "id");
        List<AnswerOption> options = jdbc.query(
                "SELECT * FROM answer_options WHERE question_version_id = ? ORDER BY position",
                OPTION_MAPPER, id);
        return new QuestionVersion(id, uuid(rs, "question_id"), rs.getInt("version"),
                rs.getString("statement"), options, instant(rs, "created_at"));
    }

    @Override
    public void saveQuiz(Quiz quiz) {
        jdbc.update("""
                INSERT INTO quizzes (id, course_id, title, description, passing_score,
                    duration_minutes, max_attempts, feedback_policy, status, created_by,
                    created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                quiz.id(), quiz.courseId(), quiz.title(), quiz.description(),
                quiz.passingScore(), quiz.durationMinutes(), quiz.maxAttempts(),
                quiz.feedbackPolicy().name(), quiz.status().name(), quiz.createdBy(),
                Timestamp.from(quiz.createdAt()), Timestamp.from(quiz.createdAt()));
    }

    @Override
    public Optional<Quiz> findQuizById(UUID quizId) {
        return jdbc.query("SELECT * FROM quizzes WHERE id = ?", QUIZ_MAPPER, quizId)
                .stream().findFirst();
    }

    @Override
    public List<Quiz> listQuizzesByCourse(UUID courseId) {
        return jdbc.query("SELECT * FROM quizzes WHERE course_id = ? ORDER BY created_at",
                QUIZ_MAPPER, courseId);
    }

    @Override
    public void updateQuizStatus(UUID quizId, String status) {
        jdbc.update("UPDATE quizzes SET status = ?, updated_at = now() WHERE id = ?",
                status, quizId);
    }

    @Override
    public void saveQuizQuestion(QuizQuestion quizQuestion) {
        jdbc.update("""
                INSERT INTO quiz_questions (quiz_id, question_id, question_version_id, position,
                    points)
                VALUES (?, ?, ?, ?, ?)
                """,
                quizQuestion.quizId(), quizQuestion.questionId(),
                quizQuestion.questionVersionId(), quizQuestion.position(),
                quizQuestion.points());
    }

    @Override
    public List<QuizQuestion> listQuizQuestions(UUID quizId) {
        return jdbc.query(
                "SELECT * FROM quiz_questions WHERE quiz_id = ? ORDER BY position",
                QUIZ_QUESTION_MAPPER, quizId);
    }

    @Override
    public boolean isQuestionInQuiz(UUID quizId, UUID questionId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM quiz_questions WHERE quiz_id = ? AND question_id = ?",
                Integer.class, quizId, questionId);
        return count != null && count > 0;
    }

    @Override
    public void saveAttempt(Attempt attempt) {
        jdbc.update("""
                INSERT INTO attempts (id, quiz_id, user_id, attempt_number, status,
                    question_order, option_order, started_at, submitted_at, score, passed, late)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                attempt.id(), attempt.quizId(), attempt.userId(), attempt.attemptNumber(),
                attempt.status().name(), joinUuids(attempt.questionOrder()),
                encodeOptionOrder(attempt.optionOrder()),
                Timestamp.from(attempt.startedAt()),
                attempt.submittedAt() == null ? null : Timestamp.from(attempt.submittedAt()),
                attempt.score(), attempt.passed(), attempt.late());
    }

    @Override
    public Optional<Attempt> findAttemptById(UUID attemptId) {
        return jdbc.query("SELECT * FROM attempts WHERE id = ?",
                        (rs, n) -> mapAttempt(rs), attemptId)
                .stream().findFirst();
    }

    @Override
    public List<Attempt> listAttemptsByQuizAndUser(UUID quizId, UUID userId) {
        return jdbc.query(
                "SELECT * FROM attempts WHERE quiz_id = ? AND user_id = ? ORDER BY attempt_number",
                (rs, n) -> mapAttempt(rs), quizId, userId);
    }

    @Override
    public List<Attempt> listAttemptsByQuiz(UUID quizId) {
        return jdbc.query("SELECT * FROM attempts WHERE quiz_id = ? ORDER BY started_at DESC",
                (rs, n) -> mapAttempt(rs), quizId);
    }

    @Override
    public int nextAttemptNumber(UUID quizId, UUID userId) {
        Integer max = jdbc.queryForObject(
                "SELECT COALESCE(MAX(attempt_number), 0) FROM attempts"
                        + " WHERE quiz_id = ? AND user_id = ?",
                Integer.class, quizId, userId);
        return (max == null ? 0 : max) + 1;
    }

    @Override
    public void updateAttempt(Attempt attempt) {
        jdbc.update("""
                UPDATE attempts SET status = ?, question_order = ?, option_order = ?,
                    submitted_at = ?, score = ?, passed = ?, late = ? WHERE id = ?
                """,
                attempt.status().name(), joinUuids(attempt.questionOrder()),
                encodeOptionOrder(attempt.optionOrder()),
                attempt.submittedAt() == null ? null : Timestamp.from(attempt.submittedAt()),
                attempt.score(), attempt.passed(), attempt.late(), attempt.id());
    }

    private Attempt mapAttempt(ResultSet rs) throws SQLException {
        return new Attempt(uuid(rs, "id"), uuid(rs, "quiz_id"), uuid(rs, "user_id"),
                rs.getInt("attempt_number"), AttemptStatus.valueOf(rs.getString("status")),
                splitUuids(rs.getString("question_order")),
                decodeOptionOrder(rs.getString("option_order")),
                instant(rs, "started_at"), instant(rs, "submitted_at"),
                (Double) rs.getObject("score"), (Boolean) rs.getObject("passed"),
                rs.getBoolean("late"));
    }

    @Override
    public void saveAttemptAnswer(AttemptAnswer answer) {
        jdbc.update("""
                INSERT INTO attempt_answers (attempt_id, question_id, question_version_id,
                    selected_option_ids, answer_text, auto_score, manual_score, feedback)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (attempt_id, question_id) DO UPDATE
                    SET selected_option_ids = EXCLUDED.selected_option_ids,
                        answer_text = EXCLUDED.answer_text,
                        auto_score = EXCLUDED.auto_score,
                        manual_score = EXCLUDED.manual_score,
                        feedback = EXCLUDED.feedback
                """,
                answer.attemptId(), answer.questionId(), answer.questionVersionId(),
                joinUuids(answer.selectedOptionIds()), answer.answerText(),
                answer.autoScore(), answer.manualScore(), answer.feedback());
    }

    @Override
    public List<AttemptAnswer> listAttemptAnswers(UUID attemptId) {
        return jdbc.query(
                "SELECT * FROM attempt_answers WHERE attempt_id = ? ORDER BY question_id",
                ANSWER_MAPPER, attemptId);
    }

    @Override
    public void saveRubric(Rubric rubric) {
        jdbc.update("INSERT INTO rubrics (id, quiz_id, title, created_by, created_at)"
                        + " VALUES (?, ?, ?, ?, ?)",
                rubric.id(), rubric.quizId(), rubric.title(), rubric.createdBy(),
                Timestamp.from(rubric.createdAt()));
        for (Rubric.RubricCriterion criterion : rubric.criteria()) {
            jdbc.update("""
                    INSERT INTO rubric_criteria (id, rubric_id, title, max_score, description)
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    criterion.id(), rubric.id(), criterion.title(), criterion.maxScore(),
                    criterion.description());
        }
    }

    @Override
    public List<Rubric> listRubricsByQuiz(UUID quizId) {
        return jdbc.query("SELECT * FROM rubrics WHERE quiz_id = ? ORDER BY created_at",
                        (rs, n) -> mapRubric(rs), quizId);
    }

    @Override
    public Optional<Rubric> findRubricById(UUID rubricId) {
        return jdbc.query("SELECT * FROM rubrics WHERE id = ?",
                        (rs, n) -> mapRubric(rs), rubricId)
                .stream().findFirst();
    }

    private Rubric mapRubric(ResultSet rs) throws SQLException {
        UUID id = uuid(rs, "id");
        List<Rubric.RubricCriterion> criteria = jdbc.query(
                "SELECT * FROM rubric_criteria WHERE rubric_id = ?",
                (r, n) -> new Rubric.RubricCriterion(uuid(r, "id"), r.getString("title"),
                        r.getDouble("max_score"), r.getString("description")),
                id);
        return new Rubric(id, uuid(rs, "quiz_id"), rs.getString("title"), criteria,
                uuid(rs, "created_by"), instant(rs, "created_at"));
    }

    @Override
    public void saveGrade(Grade grade) {
        jdbc.update("""
                INSERT INTO grades (attempt_id, grader_id, score, passed, feedback,
                    rubric_scores, graded_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (attempt_id) DO UPDATE
                    SET grader_id = EXCLUDED.grader_id, score = EXCLUDED.score,
                        passed = EXCLUDED.passed, feedback = EXCLUDED.feedback,
                        rubric_scores = EXCLUDED.rubric_scores,
                        graded_at = EXCLUDED.graded_at
                """,
                grade.attemptId(), grade.graderId(), grade.score(), grade.passed(),
                grade.feedback(), encodeRubricScores(grade.rubricScores()),
                Timestamp.from(grade.gradedAt()));
    }

    @Override
    public Optional<Grade> findGradeByAttempt(UUID attemptId) {
        return jdbc.query("SELECT * FROM grades WHERE attempt_id = ?",
                        (rs, n) -> new Grade(uuid(rs, "attempt_id"), uuid(rs, "grader_id"),
                                rs.getDouble("score"), rs.getBoolean("passed"),
                                rs.getString("feedback"),
                                decodeRubricScores(rs.getString("rubric_scores")),
                                instant(rs, "graded_at")),
                        attemptId)
                .stream().findFirst();
    }

    @Override
    public List<Attempt> listPassedAttemptsByUserAndCourse(UUID userId, UUID courseId) {
        return jdbc.query("""
                SELECT a.* FROM attempts a
                JOIN quizzes q ON q.id = a.quiz_id
                WHERE a.user_id = ? AND q.course_id = ? AND a.passed = true
                """, (rs, n) -> mapAttempt(rs), userId, courseId);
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

    private static String joinUuids(List<UUID> ids) {
        return ids.stream().map(UUID::toString).collect(Collectors.joining(","));
    }

    private static List<UUID> splitUuids(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(raw.split(",")).map(UUID::fromString).toList();
    }

    /** questionId=optId,optId;questionId=optId — só UUIDs, sem escaping necessário. */
    private static String encodeOptionOrder(Map<UUID, List<UUID>> order) {
        return order.entrySet().stream()
                .map(e -> e.getKey() + "=" + joinUuids(e.getValue()))
                .collect(Collectors.joining(";"));
    }

    private static Map<UUID, List<UUID>> decodeOptionOrder(String raw) {
        Map<UUID, List<UUID>> order = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            return order;
        }
        for (String entry : raw.split(";")) {
            int sep = entry.indexOf('=');
            if (sep < 0) {
                continue;
            }
            order.put(UUID.fromString(entry.substring(0, sep)),
                    splitUuids(entry.substring(sep + 1)));
        }
        return order;
    }

    private static String encodeRubricScores(Map<UUID, Double> scores) {
        return scores.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining(";"));
    }

    private static Map<UUID, Double> decodeRubricScores(String raw) {
        Map<UUID, Double> scores = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            return scores;
        }
        for (String entry : raw.split(";")) {
            int sep = entry.indexOf('=');
            if (sep < 0) {
                continue;
            }
            scores.put(UUID.fromString(entry.substring(0, sep)),
                    Double.parseDouble(entry.substring(sep + 1)));
        }
        return scores;
    }
}

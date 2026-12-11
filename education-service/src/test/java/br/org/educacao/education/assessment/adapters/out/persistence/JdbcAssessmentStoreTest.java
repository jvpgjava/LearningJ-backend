package br.org.educacao.education.assessment.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import br.org.educacao.education.assessment.domain.model.AnswerOption;
import br.org.educacao.education.assessment.domain.model.Attempt;
import br.org.educacao.education.assessment.domain.model.AttemptStatus;
import br.org.educacao.education.assessment.domain.model.FeedbackPolicy;
import br.org.educacao.education.assessment.domain.model.Question;
import br.org.educacao.education.assessment.domain.model.QuestionType;
import br.org.educacao.education.assessment.domain.model.QuestionVersion;
import br.org.educacao.education.assessment.domain.model.Quiz;
import br.org.educacao.education.assessment.domain.model.QuizQuestion;
import br.org.educacao.education.assessment.domain.model.QuizStatus;
import java.time.Instant;
import java.util.HashMap;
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
class JdbcAssessmentStoreTest {

    @Mock
    JdbcTemplate jdbc;

    private JdbcAssessmentStore store() {
        return new JdbcAssessmentStore(jdbc);
    }

    private final UUID userId = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();
    private final UUID questionId = UUID.randomUUID();
    private final UUID versionId = UUID.randomUUID();
    private final UUID quizId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-12-11T10:00:00Z");

    @Test
    void questoesEVersoes() {
        var store = store();
        Map<String, Object> questionRow = Map.of("id", questionId, "course_id", courseId,
                "title", "Q1", "type", "SINGLE_CHOICE", "current_version", 1,
                "created_by", userId, "created_at", now);
        Map<String, Object> versionRow = Map.of("id", versionId, "question_id", questionId,
                "version", 1, "statement", "Quanto?", "created_at", now);
        Map<String, Object> optionRow = Map.of("id", UUID.randomUUID(), "text", "2",
                "correct", true, "position", 0);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(inv -> {
                    String sql = inv.getArgument(0);
                    RowMapper<?> mapper = inv.getArgument(1);
                    if (sql.contains("answer_options")) {
                        return List.of(mapper.mapRow(
                                br.org.educacao.education.JdbcTestFixture.row(optionRow), 0));
                    }
                    if (sql.contains("question_versions")) {
                        return List.of(mapper.mapRow(
                                br.org.educacao.education.JdbcTestFixture.row(versionRow), 0));
                    }
                    return List.of(mapper.mapRow(
                            br.org.educacao.education.JdbcTestFixture.row(questionRow), 0));
                });
        store.saveQuestion(new Question(questionId, courseId, "Q1",
                QuestionType.SINGLE_CHOICE, 1, userId, now));
        assertTrue(store.findQuestionById(questionId).isPresent());
        assertEquals(1, store.listQuestionsByCourse(courseId).size());
        var version = store.findQuestionVersion(versionId).orElseThrow();
        assertEquals("Quanto?", version.statement());
        assertEquals(1, version.options().size());
        assertTrue(version.options().get(0).correct());
    }

    @Test
    void quizzesETentativas() {
        var store = store();
        Map<String, Object> quizRow = new HashMap<>();
        quizRow.put("id", quizId);
        quizRow.put("course_id", courseId);
        quizRow.put("title", "Quiz 1");
        quizRow.put("description", null);
        quizRow.put("passing_score", 60.0);
        quizRow.put("duration_minutes", 30);
        quizRow.put("max_attempts", 2);
        quizRow.put("feedback_policy", "SCORE_ONLY");
        quizRow.put("status", "PUBLISHED");
        quizRow.put("created_by", userId);
        quizRow.put("created_at", now);
        Map<String, Object> quizQuestionRow = Map.of("quiz_id", quizId,
                "question_id", questionId, "question_version_id", versionId, "position", 0,
                "points", 2.0);
        Map<String, Object> attemptRow = new HashMap<>();
        UUID attemptId = UUID.randomUUID();
        attemptRow.put("id", attemptId);
        attemptRow.put("quiz_id", quizId);
        attemptRow.put("user_id", userId);
        attemptRow.put("attempt_number", 1);
        attemptRow.put("status", "GRADED");
        attemptRow.put("question_order", questionId.toString());
        attemptRow.put("option_order", "");
        attemptRow.put("started_at", now);
        attemptRow.put("submitted_at", now);
        attemptRow.put("score", 100.0);
        attemptRow.put("passed", true);
        attemptRow.put("late", false);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(inv -> {
                    String sql = inv.getArgument(0);
                    RowMapper<?> mapper = inv.getArgument(1);
                    Map<String, Object> row = sql.contains("quiz_questions")
                            ? quizQuestionRow
                            : sql.contains("attempts") ? attemptRow : quizRow;
                    return List.of(mapper.mapRow(
                            br.org.educacao.education.JdbcTestFixture.row(row), 0));
                });
        when(jdbc.queryForObject(anyString(), any(Class.class), any(Object[].class)))
                .thenReturn(1);
        store.saveQuiz(new Quiz(quizId, courseId, "Quiz 1", null, 60.0, 30, 2,
                FeedbackPolicy.SCORE_ONLY, QuizStatus.PUBLISHED, userId, now));
        assertTrue(store.findQuizById(quizId).isPresent());
        assertEquals(1, store.listQuizzesByCourse(courseId).size());
        store.saveQuizQuestion(
                new QuizQuestion(quizId, questionId, versionId, 0, 2.0));
        assertEquals(1, store.listQuizQuestions(quizId).size());
        assertTrue(store.isQuestionInQuiz(quizId, questionId));
        Attempt attempt = new Attempt(attemptId, quizId, userId, 1, AttemptStatus.GRADED,
                List.of(questionId), Map.of(), now, now, 100.0, true, false);
        store.saveAttempt(attempt);
        assertTrue(store.findAttemptById(attemptId).isPresent());
        assertEquals(1, store.listAttemptsByQuizAndUser(quizId, userId).size());
        assertEquals(2, store.nextAttemptNumber(quizId, userId));
        assertEquals(1, store.listPassedAttemptsByUserAndCourse(userId, courseId).size());
    }
}

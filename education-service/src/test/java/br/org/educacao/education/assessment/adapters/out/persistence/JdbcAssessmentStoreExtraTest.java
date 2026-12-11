package br.org.educacao.education.assessment.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import br.org.educacao.education.JdbcTestFixture;
import br.org.educacao.education.assessment.domain.model.Attempt;
import br.org.educacao.education.assessment.domain.model.AttemptAnswer;
import br.org.educacao.education.assessment.domain.model.AttemptStatus;
import br.org.educacao.education.assessment.domain.model.Grade;
import br.org.educacao.education.assessment.domain.model.QuestionVersion;
import br.org.educacao.education.assessment.domain.model.Rubric;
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
class JdbcAssessmentStoreExtraTest {

    @Mock
    JdbcTemplate jdbc;

    private JdbcAssessmentStore store() {
        return new JdbcAssessmentStore(jdbc);
    }

    private final UUID userId = UUID.randomUUID();
    private final UUID quizId = UUID.randomUUID();
    private final UUID questionId = UUID.randomUUID();
    private final UUID versionId = UUID.randomUUID();
    private final UUID attemptId = UUID.randomUUID();
    private final UUID rubricId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-12-11T10:00:00Z");

    @Test
    void respostasRubricasENotas() {
        var store = store();
        Map<String, Object> answerRow = new HashMap<>();
        answerRow.put("attempt_id", attemptId);
        answerRow.put("question_id", questionId);
        answerRow.put("question_version_id", versionId);
        answerRow.put("selected_option_ids", "");
        answerRow.put("answer_text", "texto");
        answerRow.put("auto_score", null);
        answerRow.put("manual_score", 0.8);
        answerRow.put("feedback", "bom");
        Map<String, Object> rubricRow = Map.of("id", rubricId, "quiz_id", quizId,
                "title", "Clareza", "created_by", userId, "created_at", now);
        UUID criterionId = UUID.randomUUID();
        Map<String, Object> criterionRow = Map.of("id", criterionId, "title", "Estrutura",
                "max_score", 2.0, "description", "organização");
        Map<String, Object> gradeRow = new HashMap<>();
        gradeRow.put("attempt_id", attemptId);
        gradeRow.put("grader_id", userId);
        gradeRow.put("score", 80.0);
        gradeRow.put("passed", true);
        gradeRow.put("feedback", "bom");
        gradeRow.put("rubric_scores", criterionId + "=2.0");
        gradeRow.put("graded_at", now);
        Map<String, Object> attemptRow = new HashMap<>();
        attemptRow.put("id", attemptId);
        attemptRow.put("quiz_id", quizId);
        attemptRow.put("user_id", userId);
        attemptRow.put("attempt_number", 1);
        attemptRow.put("status", "GRADED");
        attemptRow.put("question_order", questionId.toString());
        attemptRow.put("option_order", "");
        attemptRow.put("started_at", now);
        attemptRow.put("submitted_at", now);
        attemptRow.put("score", 80.0);
        attemptRow.put("passed", true);
        attemptRow.put("late", false);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(inv -> {
                    String sql = inv.getArgument(0);
                    RowMapper<?> mapper = inv.getArgument(1);
                    Map<String, Object> row;
                    if (sql.contains("attempt_answers")) {
                        row = answerRow;
                    } else if (sql.contains("rubric_criteria")) {
                        row = criterionRow;
                    } else if (sql.contains("rubrics")) {
                        row = rubricRow;
                    } else if (sql.contains("grades")) {
                        row = gradeRow;
                    } else {
                        row = attemptRow;
                    }
                    return List.of(mapper.mapRow(JdbcTestFixture.row(row), 0));
                });
        AttemptAnswer answer = new AttemptAnswer(attemptId, questionId, versionId, List.of(),
                "texto", null, 0.8, "bom");
        store.saveAttemptAnswer(answer);
        assertEquals(1, store.listAttemptAnswers(attemptId).size());
        assertEquals(0.8, store.listAttemptAnswers(attemptId).get(0).manualScore());
        Rubric rubric = new Rubric(rubricId, quizId, "Clareza",
                List.of(new Rubric.RubricCriterion(criterionId, "Estrutura", 2.0,
                        "organização")),
                userId, now);
        store.saveRubric(rubric);
        assertEquals(1, store.listRubricsByQuiz(quizId).size());
        assertTrue(store.findRubricById(rubricId).isPresent());
        assertEquals(1, store.findRubricById(rubricId).get().criteria().size());
        Grade grade = new Grade(attemptId, userId, 80.0, true, "bom",
                Map.of(criterionId, 2.0), now);
        store.saveGrade(grade);
        assertTrue(store.findGradeByAttempt(attemptId).isPresent());
        assertEquals(2.0, store.findGradeByAttempt(attemptId).get().rubricScores()
                .get(criterionId));
        Attempt attempt = new Attempt(attemptId, quizId, userId, 1, AttemptStatus.GRADED,
                List.of(questionId), Map.of(), now, now, 80.0, true, false);
        store.updateAttempt(attempt);
        assertEquals(1, store.listAttemptsByQuiz(quizId).size());
    }

    @Test
    void versaoDeQuestaoPorNumero() {
        var store = store();
        Map<String, Object> versionRow = Map.of("id", versionId, "question_id", questionId,
                "version", 2, "statement", "Novo", "created_at", now);
        Map<String, Object> optionRow = Map.of("id", UUID.randomUUID(), "text", "2",
                "correct", true, "position", 0);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(inv -> {
                    String sql = inv.getArgument(0);
                    RowMapper<?> mapper = inv.getArgument(1);
                    Map<String, Object> row = sql.contains("answer_options") ? optionRow
                            : versionRow;
                    return List.of(mapper.mapRow(JdbcTestFixture.row(row), 0));
                });
        QuestionVersion version = new QuestionVersion(versionId, questionId, 2, "Novo",
                List.of(), now);
        store.saveQuestionVersion(version);
        store.updateQuestionVersion(questionId, 2);
        var found = store.findQuestionVersion(questionId, 2).orElseThrow();
        assertEquals(2, found.version());
        assertEquals("Novo", found.statement());
        store.updateQuizStatus(quizId, "PUBLISHED");
    }
}

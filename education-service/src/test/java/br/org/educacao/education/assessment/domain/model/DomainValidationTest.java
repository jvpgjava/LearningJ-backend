package br.org.educacao.education.assessment.domain.model;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DomainValidationTest {

    private final UUID id = UUID.randomUUID();
    private final Instant now = Instant.now();

    @Test
    void rubricaExigeTituloECriterioValido() {
        assertThrows(IllegalArgumentException.class,
                () -> new Rubric(id, id, "", List.of(), id, now));
        assertThrows(IllegalArgumentException.class,
                () -> new Rubric.RubricCriterion(id, "C", 0.0, null));
        assertThrows(IllegalArgumentException.class,
                () -> new Rubric.RubricCriterion(id, "", 1.0, null));
    }

    @Test
    void questaoQuizETentativaValidamLimites() {
        assertThrows(IllegalArgumentException.class,
                () -> new Question(id, id, "", QuestionType.ESSAY, 1, id, now));
        assertThrows(IllegalArgumentException.class,
                () -> new Question(id, id, "Q", QuestionType.ESSAY, 0, id, now));
        assertThrows(IllegalArgumentException.class,
                () -> new Quiz(id, id, "Quiz", null, 101.0, null, null,
                        FeedbackPolicy.SCORE_ONLY, QuizStatus.DRAFT, id, now));
        assertThrows(IllegalArgumentException.class,
                () -> new Quiz(id, id, "Quiz", null, 60.0, 0, null,
                        FeedbackPolicy.SCORE_ONLY, QuizStatus.DRAFT, id, now));
        assertThrows(IllegalArgumentException.class,
                () -> new Quiz(id, id, "Quiz", null, 60.0, null, 0,
                        FeedbackPolicy.SCORE_ONLY, QuizStatus.DRAFT, id, now));
        assertThrows(IllegalArgumentException.class,
                () -> new QuizQuestion(id, id, id, 0, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> new Attempt(id, id, id, 0, AttemptStatus.IN_PROGRESS, List.of(),
                        null, now, null, null, null, false));
        assertThrows(IllegalArgumentException.class,
                () -> new AttemptAnswer(id, id, id, List.of(), null, 1.5, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> new AttemptAnswer(id, id, id, List.of(), null, null, -0.1, null));
        assertThrows(IllegalArgumentException.class,
                () -> new Grade(id, id, 101.0, true, null, null, now));
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerOption(id, "", true, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionVersion(id, id, 1, "", List.of(), now));
    }
}

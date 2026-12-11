package br.org.educacao.education.assessment.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import br.org.educacao.education.assessment.domain.model.AnswerOption;
import br.org.educacao.education.assessment.domain.model.AttemptAnswer;
import br.org.educacao.education.assessment.domain.model.QuestionType;
import br.org.educacao.education.assessment.domain.model.QuestionVersion;
import br.org.educacao.education.assessment.domain.model.QuizQuestion;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AttemptGraderTest {

    private static final UUID Q = UUID.randomUUID();
    private static final UUID V = UUID.randomUUID();
    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();

    private QuestionVersion version(QuestionType type, AnswerOption... options) {
        return new QuestionVersion(V, Q, 1, "enunciado", List.of(options), Instant.now());
    }

    private AttemptAnswer answer(UUID... selected) {
        return new AttemptAnswer(UUID.randomUUID(), Q, V, List.of(selected), null, null, null,
                null);
    }

    @Test
    void multiplaEscolhaCertaValeUm() {
        var version = version(QuestionType.SINGLE_CHOICE,
                new AnswerOption(A, "a", true, 0), new AnswerOption(B, "b", false, 1));
        assertEquals(1.0, AttemptGrader.autoScore(QuestionType.SINGLE_CHOICE, version,
                answer(A)));
        assertEquals(0.0, AttemptGrader.autoScore(QuestionType.SINGLE_CHOICE, version,
                answer(B)));
    }

    @Test
    void multiplasRespostasParcialComPenalidade() {
        UUID c = UUID.randomUUID();
        var version = version(QuestionType.MULTIPLE_CHOICE,
                new AnswerOption(A, "a", true, 0), new AnswerOption(B, "b", true, 1),
                new AnswerOption(c, "c", false, 2));
        assertEquals(0.5, AttemptGrader.autoScore(QuestionType.MULTIPLE_CHOICE, version,
                answer(A)));
        assertEquals(1.0, AttemptGrader.autoScore(QuestionType.MULTIPLE_CHOICE, version,
                answer(A, B)));
        assertEquals(0.0, AttemptGrader.autoScore(QuestionType.MULTIPLE_CHOICE, version,
                answer(A, c)));
    }

    @Test
    void discursivaNaoTemNotaAutomatica() {
        var version = version(QuestionType.ESSAY);
        assertNull(AttemptGrader.autoScore(QuestionType.ESSAY, version, answer()));
    }

    @Test
    void notaTotalPonderadaENulaComPendente() {
        UUID q2 = UUID.randomUUID();
        var questions = List.of(new QuizQuestion(UUID.randomUUID(), Q, V, 0, 2.0),
                new QuizQuestion(UUID.randomUUID(), q2, V, 1, 1.0));
        var answers = List.of(
                new AttemptAnswer(UUID.randomUUID(), Q, V, List.of(), null, 1.0, null, null),
                new AttemptAnswer(UUID.randomUUID(), q2, V, List.of(), "texto", null, null,
                        null));
        assertNull(AttemptGrader.totalScore(questions, answers));
        var graded = List.of(
                new AttemptAnswer(UUID.randomUUID(), Q, V, List.of(), null, 1.0, null, null),
                new AttemptAnswer(UUID.randomUUID(), q2, V, List.of(), "texto", null, 0.5,
                        null));
        assertEquals(83.33333333333333, AttemptGrader.totalScore(questions, graded), 0.001);
    }
}

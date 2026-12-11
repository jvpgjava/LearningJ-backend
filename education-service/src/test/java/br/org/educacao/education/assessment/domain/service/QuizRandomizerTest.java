package br.org.educacao.education.assessment.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import br.org.educacao.education.assessment.domain.model.AnswerOption;
import br.org.educacao.education.assessment.domain.model.QuestionVersion;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class QuizRandomizerTest {

    @Test
    void mesmaSeedGeraMesmaOrdemETentativaDiferenteMuda() {
        UUID quiz = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        List<UUID> questions = List.of(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        long seed = QuizRandomizer.seed(quiz, user, 1);
        assertEquals(QuizRandomizer.shuffleQuestions(questions, seed),
                QuizRandomizer.shuffleQuestions(questions, seed));
        assertNotEquals(QuizRandomizer.shuffleQuestions(questions, seed),
                QuizRandomizer.shuffleQuestions(questions, QuizRandomizer.seed(quiz, user, 2)));
    }

    @Test
    void opcoesEmbaralhadasDeterministicamente() {
        UUID questionId = UUID.randomUUID();
        var version = new QuestionVersion(UUID.randomUUID(), questionId, 1, "enunciado",
                List.of(new AnswerOption(UUID.randomUUID(), "a", true, 0),
                        new AnswerOption(UUID.randomUUID(), "b", false, 1),
                        new AnswerOption(UUID.randomUUID(), "c", false, 2)),
                Instant.now());
        var first = QuizRandomizer.shuffleOptions(List.of(version), 42L);
        var second = QuizRandomizer.shuffleOptions(List.of(version), 42L);
        assertEquals(first, second);
    }
}

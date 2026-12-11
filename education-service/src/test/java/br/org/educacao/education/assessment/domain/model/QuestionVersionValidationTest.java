package br.org.educacao.education.assessment.domain.model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class QuestionVersionValidationTest {

    private AnswerOption opt(boolean correct) {
        return new AnswerOption(UUID.randomUUID(), "texto", correct, 0);
    }

    @Test
    void multiplaEscolhaExigeExatamenteUmaCorreta() {
        assertThrows(IllegalArgumentException.class, () -> QuestionVersion.validateOptions(
                QuestionType.SINGLE_CHOICE, List.of(opt(true), opt(true))));
        assertThrows(IllegalArgumentException.class, () -> QuestionVersion.validateOptions(
                QuestionType.SINGLE_CHOICE, List.of(opt(false), opt(false))));
        assertDoesNotThrow(() -> QuestionVersion.validateOptions(
                QuestionType.SINGLE_CHOICE, List.of(opt(true), opt(false))));
    }

    @Test
    void verdadeiroFalsoExigeDuasOpcoes() {
        assertThrows(IllegalArgumentException.class, () -> QuestionVersion.validateOptions(
                QuestionType.TRUE_FALSE, List.of(opt(true))));
    }

    @Test
    void discursivaNaoAceitaOpcoes() {
        assertThrows(IllegalArgumentException.class, () -> QuestionVersion.validateOptions(
                QuestionType.ESSAY, List.of(opt(true))));
        assertDoesNotThrow(
                () -> QuestionVersion.validateOptions(QuestionType.ESSAY, List.of()));
    }

    @Test
    void multiplasRespostasExigeAoMenosUmaCorreta() {
        assertThrows(IllegalArgumentException.class, () -> QuestionVersion.validateOptions(
                QuestionType.MULTIPLE_CHOICE, List.of(opt(false), opt(false))));
        assertDoesNotThrow(() -> QuestionVersion.validateOptions(
                QuestionType.MULTIPLE_CHOICE, List.of(opt(true), opt(true), opt(false))));
    }
}

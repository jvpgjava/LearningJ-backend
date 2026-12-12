package br.org.educacao.ai.generation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.ai.generation.application.usecase.OfflineStructuredGenerator;
import br.org.educacao.ai.generation.application.usecase.StructuredOutputValidator;
import br.org.educacao.ai.generation.domain.model.GenerationKind;
import org.junit.jupiter.api.Test;

class StructuredOutputValidatorTest {

    private final StructuredOutputValidator validator = new StructuredOutputValidator();
    private final OfflineStructuredGenerator offline = new OfflineStructuredGenerator();

    @Test
    void todosOsMoldesOfflinePassamNoSchema() {
        for (GenerationKind kind : GenerationKind.values()) {
            String raw = offline.generate(kind, "frações", "MEDIUM", "JAVA");
            StructuredOutputValidator.Validated validated = validator.validate(kind, raw);
            assertTrue(validated.contentJson().contains("title"), kind.name());
        }
    }

    @Test
    void gabaritoSaiDoConteudoEficaSeparado() {
        String raw = offline.generate(GenerationKind.QUIZ, "frações", null, null);
        StructuredOutputValidator.Validated validated =
                validator.validate(GenerationKind.QUIZ, raw);
        assertFalse(validated.contentJson().contains("correctIndex"));
        assertFalse(validated.contentJson().contains("explanation"));
        assertTrue(validated.answerKeyJson().contains("correctIndex"));
    }

    @Test
    void saidaInvalidaNaoViraRascunho() {
        assertThrows(StructuredOutputValidator.InvalidOutputException.class,
                () -> validator.validate(GenerationKind.QUIZ, "não é json"));
        assertThrows(StructuredOutputValidator.InvalidOutputException.class,
                () -> validator.validate(GenerationKind.QUIZ, "{\"title\":\"x\"}"));
        assertThrows(StructuredOutputValidator.InvalidOutputException.class,
                () -> validator.validate(GenerationKind.CHALLENGE,
                        "{\"title\":\"x\",\"difficulty\":\"EXTREME\"}"));
        assertThrows(StructuredOutputValidator.InvalidOutputException.class,
                () -> validator.validate(GenerationKind.FLASHCARDS, "[]"));
        assertThrows(StructuredOutputValidator.InvalidOutputException.class,
                () -> validator.validate(GenerationKind.SUMMARY, ""));
    }

    @Test
    void desafioSemTestesOcultosEhRejeitado() {
        String raw = offline.generate(GenerationKind.CHALLENGE, "arrays", "EASY", "JAVA")
                .replace("\"hiddenTests\"", "\"hidden\"");
        assertThrows(StructuredOutputValidator.InvalidOutputException.class,
                () -> validator.validate(GenerationKind.CHALLENGE, raw));
    }

    @Test
    void dicaComSolucaoEhRejeitadaERevisaoValidaPassa() {
        assertThrows(StructuredOutputValidator.InvalidOutputException.class,
                () -> validator.validateHint("{\"hint\":\"x\",\"solution\":\"y\"}"));
        String hint = validator.validateHint(offline.hint("some pares", 2));
        assertTrue(hint.contains("hint"));
        String review = validator.validateCodeReview(offline.codeReview("JAVA",
                "class Main { // TODO\n }"));
        assertTrue(review.contains("TODO"));
        assertEquals(3, offline.hint("x", 3).contains("level") ? 3 : 0);
    }
}

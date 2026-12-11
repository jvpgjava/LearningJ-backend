package br.org.educacao.education.assessment.domain.model;

import java.util.UUID;

/** Questão fixada num quiz, com a versão respondida e o peso em pontos. */
public record QuizQuestion(UUID quizId, UUID questionId, UUID questionVersionId,
                           int position, double points) {

    public QuizQuestion {
        if (points <= 0) {
            throw new IllegalArgumentException("pontos devem ser positivos");
        }
    }
}

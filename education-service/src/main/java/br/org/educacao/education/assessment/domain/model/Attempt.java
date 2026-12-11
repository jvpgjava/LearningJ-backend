package br.org.educacao.education.assessment.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Tentativa de quiz. A ordem das questões e das opções é embaralhada de
 * forma determinística (seed = quiz + aluno + número da tentativa) e
 * registrada aqui, para a mesma tentativa sempre exibir a mesma ordem.
 */
public record Attempt(UUID id, UUID quizId, UUID userId, int attemptNumber,
                      AttemptStatus status, List<UUID> questionOrder,
                      Map<UUID, List<UUID>> optionOrder, Instant startedAt,
                      Instant submittedAt, Double score, Boolean passed, boolean late) {

    public Attempt {
        questionOrder = questionOrder == null ? List.of() : List.copyOf(questionOrder);
        optionOrder = optionOrder == null ? Map.of() : Map.copyOf(optionOrder);
        if (attemptNumber < 1) {
            throw new IllegalArgumentException("número da tentativa inválido");
        }
    }

    public boolean isSubmitted() {
        return status != AttemptStatus.IN_PROGRESS;
    }

    /** Há questão sem nota automática nem manual: correção manual pendente. */
    public boolean manualPending(List<AttemptAnswer> answers) {
        return answers.stream().anyMatch(a -> a.effectiveScore() == null);
    }
}

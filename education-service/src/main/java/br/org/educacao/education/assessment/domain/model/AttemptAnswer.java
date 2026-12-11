package br.org.educacao.education.assessment.domain.model;

import java.util.List;
import java.util.UUID;

/** Resposta de uma questão numa tentativa. Nota é fração de 0 a 1 dos pontos. */
public record AttemptAnswer(UUID attemptId, UUID questionId, UUID questionVersionId,
                            List<UUID> selectedOptionIds, String answerText,
                            Double autoScore, Double manualScore, String feedback) {

    public AttemptAnswer {
        selectedOptionIds = selectedOptionIds == null ? List.of()
                : List.copyOf(selectedOptionIds);
        if (autoScore != null && (autoScore < 0 || autoScore > 1)) {
            throw new IllegalArgumentException("nota automática inválida");
        }
        if (manualScore != null && (manualScore < 0 || manualScore > 1)) {
            throw new IllegalArgumentException("nota manual inválida");
        }
    }

    public Double effectiveScore() {
        return manualScore != null ? manualScore : autoScore;
    }
}

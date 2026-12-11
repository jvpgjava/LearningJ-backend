package br.org.educacao.education.assessment.domain.model;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Correção manual registrada: nota final, parecer e notas por critério da rubrica. */
public record Grade(UUID attemptId, UUID graderId, double score, boolean passed,
                    String feedback, Map<UUID, Double> rubricScores, Instant gradedAt) {

    public Grade {
        rubricScores = rubricScores == null ? Map.of() : Map.copyOf(rubricScores);
        if (score < 0 || score > 100) {
            throw new IllegalArgumentException("nota inválida");
        }
    }
}

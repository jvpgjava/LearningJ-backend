package br.org.educacao.education.assessment.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Rubric(UUID id, UUID quizId, String title, List<RubricCriterion> criteria,
                     UUID createdBy, Instant createdAt) {

    public Rubric {
        if (title == null || title.isBlank() || title.length() > 200) {
            throw new IllegalArgumentException("título inválido");
        }
        criteria = criteria == null ? List.of() : List.copyOf(criteria);
    }

    public record RubricCriterion(UUID id, String title, double maxScore, String description) {

        public RubricCriterion {
            if (title == null || title.isBlank() || title.length() > 200) {
                throw new IllegalArgumentException("título do critério inválido");
            }
            if (maxScore <= 0) {
                throw new IllegalArgumentException("pontuação máxima inválida");
            }
        }
    }
}

package br.org.educacao.education.assessment.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Quiz(UUID id, UUID courseId, String title, String description,
                   double passingScore, Integer durationMinutes, Integer maxAttempts,
                   FeedbackPolicy feedbackPolicy, QuizStatus status, UUID createdBy,
                   Instant createdAt) {

    public Quiz {
        if (title == null || title.isBlank() || title.length() > 200) {
            throw new IllegalArgumentException("título inválido");
        }
        if (passingScore < 0 || passingScore > 100) {
            throw new IllegalArgumentException("nota mínima deve estar entre 0 e 100");
        }
        if (durationMinutes != null && durationMinutes < 1) {
            throw new IllegalArgumentException("duração inválida");
        }
        if (maxAttempts != null && maxAttempts < 1) {
            throw new IllegalArgumentException("limite de tentativas inválido");
        }
        if (description != null && description.length() > 2000) {
            throw new IllegalArgumentException("descrição longa demais");
        }
    }
}

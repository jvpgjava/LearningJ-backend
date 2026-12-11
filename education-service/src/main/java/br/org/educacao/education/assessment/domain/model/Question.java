package br.org.educacao.education.assessment.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Question(UUID id, UUID courseId, String title, QuestionType type,
                       int currentVersion, UUID createdBy, Instant createdAt) {

    public Question {
        if (title == null || title.isBlank() || title.length() > 200) {
            throw new IllegalArgumentException("título inválido");
        }
        if (currentVersion < 1) {
            throw new IllegalArgumentException("versão inválida");
        }
    }
}

package br.org.educacao.education.path.domain.model;

import java.time.Instant;
import java.util.UUID;

public record ProjectSubmission(UUID id, UUID pathId, UUID userId, String title,
                                String description, PortfolioUrl portfolioUrl,
                                SubmissionStatus status, String feedback,
                                Instant submittedAt, Instant reviewedAt) {

    public ProjectSubmission {
        if (title == null || title.isBlank() || title.length() > 200) {
            throw new IllegalArgumentException("título inválido");
        }
        if (description != null && description.length() > 2000) {
            throw new IllegalArgumentException("descrição longa demais");
        }
    }
}

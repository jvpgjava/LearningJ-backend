package br.org.educacao.education.challenge.domain.model;

import java.time.Instant;
import java.util.UUID;

public record ImportedDraft(UUID id, UUID ownerId, UUID generationJobId, String kind,
                            String contentJson, String answerKeyJson, String status,
                            UUID challengeId, Instant createdAt) {
}

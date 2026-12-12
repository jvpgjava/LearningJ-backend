package br.org.educacao.education.challenge.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Challenge(UUID id, UUID ownerId, String status, int currentVersion,
                        Integer publishedVersion, String validationStatus,
                        Integer validatedVersion, UUID reviewedBy, Instant reviewedAt,
                        Instant createdAt, Instant updatedAt) {

    public Challenge withStatus(String newStatus, Instant now) {
        return new Challenge(id, ownerId, newStatus, currentVersion, publishedVersion,
                validationStatus, validatedVersion, reviewedBy, reviewedAt, createdAt, now);
    }

    public Challenge reviewed(String newStatus, UUID reviewer, Instant now) {
        return new Challenge(id, ownerId, newStatus, currentVersion, publishedVersion,
                validationStatus, validatedVersion, reviewer, now, createdAt, now);
    }

    public Challenge newVersion(int version, Instant now) {
        return new Challenge(id, ownerId, status, version, publishedVersion,
                "NOT_VALIDATED", null, reviewedBy, reviewedAt, createdAt, now);
    }

    public Challenge validation(String validation, Integer version, Instant now) {
        return new Challenge(id, ownerId, status, currentVersion, publishedVersion, validation,
                version, reviewedBy, reviewedAt, createdAt, now);
    }

    public Challenge published(Instant now) {
        return new Challenge(id, ownerId, "PUBLISHED", currentVersion, currentVersion,
                validationStatus, validatedVersion, reviewedBy, reviewedAt, createdAt, now);
    }
}

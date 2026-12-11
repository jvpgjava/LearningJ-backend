package br.org.educacao.education.learning.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Enrollment(UUID userId, UUID courseId, EnrollmentStatus status,
                         Instant enrolledAt, Instant completedAt) {

    public Enrollment {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(enrolledAt, "enrolledAt");
    }

    public boolean isActive() {
        return status == EnrollmentStatus.ACTIVE;
    }

    public boolean isCompleted() {
        return completedAt != null;
    }
}

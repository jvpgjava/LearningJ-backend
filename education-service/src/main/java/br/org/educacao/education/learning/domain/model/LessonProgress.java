package br.org.educacao.education.learning.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record LessonProgress(UUID userId, UUID lessonId, UUID courseId, int positionSeconds,
                             boolean completed, Instant updatedAt) {

    public LessonProgress {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(lessonId, "lessonId");
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (positionSeconds < 0) {
            throw new IllegalArgumentException("positionSeconds não pode ser negativo");
        }
    }
}

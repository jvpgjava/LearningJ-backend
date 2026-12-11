package br.org.educacao.education.catalog.domain.service;

import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import java.util.Map;
import java.util.Set;

/**
 * Máquina de estados do curso. Transições permitidas:
 * DRAFT -> IN_REVIEW -> APPROVED -> PUBLISHED -> ARCHIVED, e
 * IN_REVIEW -> DRAFT (rejeição com parecer).
 */
public final class CourseLifecycle {

    private static final Map<CourseStatus, Set<CourseStatus>> ALLOWED = Map.of(
            CourseStatus.DRAFT, Set.of(CourseStatus.IN_REVIEW),
            CourseStatus.IN_REVIEW, Set.of(CourseStatus.APPROVED, CourseStatus.DRAFT),
            CourseStatus.APPROVED, Set.of(CourseStatus.PUBLISHED),
            CourseStatus.PUBLISHED, Set.of(CourseStatus.ARCHIVED),
            CourseStatus.ARCHIVED, Set.of());

    private CourseLifecycle() {
    }

    public static boolean canTransition(CourseStatus from, CourseStatus to) {
        return ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    public static void requireTransition(CourseStatus from, CourseStatus to) {
        if (!canTransition(from, to)) {
            throw new ConflictException("transição inválida de " + from + " para " + to);
        }
    }

    public static boolean canEnroll(CourseStatus status) {
        return status == CourseStatus.PUBLISHED;
    }

    public static boolean isEditable(CourseStatus status) {
        return status == CourseStatus.DRAFT || status == CourseStatus.IN_REVIEW;
    }
}

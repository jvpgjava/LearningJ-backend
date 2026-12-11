package br.org.educacao.education.path.domain.service;

import br.org.educacao.education.path.domain.model.PathCourse;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Garante que os pré-requisitos de uma trilha não formam ciclo. */
public final class PathCycleGuard {

    private PathCycleGuard() {
    }

    public static void requireAcyclic(List<PathCourse> courses) {
        Map<UUID, UUID> prerequisiteOf = new HashMap<>();
        for (PathCourse course : courses) {
            prerequisiteOf.put(course.courseId(), course.prerequisiteCourseId());
        }
        for (UUID courseId : prerequisiteOf.keySet()) {
            Set<UUID> seen = new HashSet<>();
            UUID current = courseId;
            while (current != null) {
                if (!seen.add(current)) {
                    throw new IllegalArgumentException(
                            "pré-requisitos formam ciclo na trilha");
                }
                current = prerequisiteOf.get(current);
            }
        }
    }
}

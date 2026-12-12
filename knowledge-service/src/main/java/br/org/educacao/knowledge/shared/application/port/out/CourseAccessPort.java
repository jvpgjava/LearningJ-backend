package br.org.educacao.knowledge.shared.application.port.out;

import java.util.UUID;

/**
 * Autoridade de acesso ao curso no education-service
 * (POST /internal/v1/courses/{id}/access-check). Falha de comunicação
 * lança UnavailableException: nunca libera contexto (fail-closed).
 */
public interface CourseAccessPort {

    record CourseAccess(boolean allowed, boolean canEdit, boolean enrolled,
                        String courseStatus, boolean lessonBelongsToCourse) {
    }

    CourseAccess check(UUID userId, UUID courseId, UUID lessonId);
}

package br.org.educacao.education.adapters.in.web.v1.controller;

import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Autoridade de acesso ao conteúdo do curso para Knowledge/AI (F04):
 * dono/colaborador com edição ou aluno matriculado em curso publicado.
 * Rota interna (X-Service-Token), nunca roteada pelo gateway.
 */
@RestController
@RequestMapping("/internal/v1/courses")
public class InternalCourseAccessController {

    public record AccessCheckRequest(@NotNull UUID userId, UUID lessonId) {
    }

    public record AccessCheckResponse(UUID courseId, boolean allowed, boolean canEdit,
                                      boolean enrolled, String courseStatus, UUID lessonId,
                                      boolean lessonBelongsToCourse) {
    }

    private final CatalogStore catalog;
    private final CourseAccess access;
    private final LearningStore learning;

    public InternalCourseAccessController(CatalogStore catalog, CourseAccess access,
                                          LearningStore learning) {
        this.catalog = catalog;
        this.access = access;
        this.learning = learning;
    }

    @PostMapping("/{courseId}/access-check")
    public AccessCheckResponse check(@PathVariable UUID courseId,
                                     @Valid @RequestBody AccessCheckRequest request) {
        Course course = catalog.findCourseById(courseId)
                .orElseThrow(() -> new NotFoundException("curso não encontrado"));
        boolean canEdit = access.canEdit(request.userId(), course);
        boolean enrolled = learning.findEnrollment(request.userId(), courseId)
                .map(e -> e.isActive()).orElse(false);
        boolean allowed = canEdit
                || (course.status() == CourseStatus.PUBLISHED && enrolled);
        boolean lessonBelongs = false;
        if (request.lessonId() != null) {
            lessonBelongs = catalog.findLessonById(request.lessonId())
                    .flatMap(lesson -> catalog.findModuleById(lesson.moduleId()))
                    .map(module -> module.courseId().equals(courseId))
                    .orElse(false);
            if (!lessonBelongs) {
                allowed = false;
            }
        }
        return new AccessCheckResponse(courseId, allowed, canEdit, enrolled,
                course.status().name(), request.lessonId(), lessonBelongs);
    }
}

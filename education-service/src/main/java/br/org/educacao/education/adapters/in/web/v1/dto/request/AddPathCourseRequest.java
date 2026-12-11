package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AddPathCourseRequest(
        @NotNull UUID courseId,
        UUID prerequisiteCourseId) {
}

package br.org.educacao.education.adapters.in.web.v1.dto.response;

import br.org.educacao.education.catalog.domain.model.Course;
import java.util.UUID;

public record CourseSummaryResponse(UUID id, String slug, String title, String description,
                                    String level, Integer workloadHours, String coverUrl,
                                    UUID ownerId, String status, int version) {

    public static CourseSummaryResponse from(Course course) {
        return new CourseSummaryResponse(course.id(), course.slug(), course.title(),
                course.description(), course.level().name(), course.workloadHours(),
                course.coverUrl(), course.ownerId(), course.status().name(), course.version());
    }
}

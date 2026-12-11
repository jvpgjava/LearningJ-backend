package br.org.educacao.education.adapters.in.web.v1.dto.response;

import br.org.educacao.education.catalog.application.query.PageResult;
import br.org.educacao.education.catalog.domain.model.Course;
import java.util.List;

public record PageResponse<T>(List<T> items, long total, int page, int size) {

    public static PageResponse<CourseSummaryResponse> fromCourses(
            PageResult<Course> page) {
        return new PageResponse<>(page.items().stream().map(CourseSummaryResponse::from).toList(),
                page.total(), page.page(), page.size());
    }
}

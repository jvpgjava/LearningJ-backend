package br.org.educacao.education.adapters.in.web.v1.controller;

import br.org.educacao.education.adapters.in.web.v1.dto.response.CategoryResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.CourseDetailResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.CourseSummaryResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.PageResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.TagResponse;
import br.org.educacao.education.catalog.application.port.in.PublicCatalogUseCase;
import br.org.educacao.education.catalog.application.query.CatalogFilter;
import br.org.educacao.education.catalog.domain.model.CourseLevel;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PublicCatalogController {

    private final PublicCatalogUseCase catalog;

    public PublicCatalogController(PublicCatalogUseCase catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/courses")
    public PageResponse<CourseSummaryResponse> listCourses(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String level,
            @RequestParam(required = false, defaultValue = "createdAt") String sort,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        CourseLevel parsedLevel = level == null ? null : CourseLevel.valueOf(level.toUpperCase());
        CatalogFilter filter = new CatalogFilter(query, category, tag, parsedLevel, sort);
        return PageResponse.fromCourses(catalog.listPublishedCourses(filter, page, size));
    }

    @GetMapping("/courses/{slug}")
    public CourseDetailResponse getCourse(@PathVariable String slug) {
        return CourseDetailResponse.from(catalog.getPublishedCourse(slug));
    }

    @GetMapping("/categories")
    public List<CategoryResponse> listCategories() {
        return catalog.listCategories().stream().map(CategoryResponse::from).toList();
    }

    @GetMapping("/tags")
    public List<TagResponse> listTags() {
        return catalog.listTags().stream().map(TagResponse::from).toList();
    }
}

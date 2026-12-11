package br.org.educacao.education.catalog.application.query;

import br.org.educacao.education.catalog.domain.model.CourseLevel;

public record CatalogFilter(String query, String categorySlug, String tagSlug,
                            CourseLevel level, String sort) {

    public CatalogFilter {
        if (sort != null && !sort.equals("title") && !sort.equals("createdAt")
                && !sort.equals("workloadHours")) {
            throw new IllegalArgumentException("sort inválido: " + sort);
        }
    }
}

package br.org.educacao.education.adapters.in.web.v1.dto.response;

import br.org.educacao.education.catalog.domain.model.Category;
import br.org.educacao.education.catalog.domain.model.Tag;
import java.util.UUID;

public record CategoryResponse(UUID id, String slug, String name) {

    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.id(), category.slug(), category.name());
    }
}

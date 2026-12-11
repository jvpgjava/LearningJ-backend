package br.org.educacao.education.adapters.in.web.v1.dto.response;

import br.org.educacao.education.catalog.domain.model.Tag;
import java.util.UUID;

public record TagResponse(UUID id, String slug, String name) {

    public static TagResponse from(Tag tag) {
        return new TagResponse(tag.id(), tag.slug(), tag.name());
    }
}

package br.org.educacao.community.social.domain.model;

import java.util.Objects;
import java.util.UUID;

public record Post(UUID id, UUID authorId, String content, Visibility visibility, PostStatus status) {

    public Post {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(authorId, "authorId");
        Objects.requireNonNull(visibility, "visibility");
        Objects.requireNonNull(status, "status");
        if (content == null || content.isBlank() || content.length() > 5000) {
            throw new IllegalArgumentException("content obrigatório com no máximo 5000 caracteres");
        }
    }
}

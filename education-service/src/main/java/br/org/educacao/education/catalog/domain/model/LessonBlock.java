package br.org.educacao.education.catalog.domain.model;

import java.util.Objects;
import java.util.UUID;

public record LessonBlock(UUID id, UUID lessonId, BlockKind kind, String content, int position) {

    public LessonBlock {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(lessonId, "lessonId");
        Objects.requireNonNull(kind, "kind");
        if (content == null || content.length() > 20000) {
            throw new IllegalArgumentException("content obrigatório com no máximo 20000 caracteres");
        }
        if (position < 0) {
            throw new IllegalArgumentException("position não pode ser negativa");
        }
    }

    public static LessonBlock create(UUID id, UUID lessonId, BlockKind kind, String rawContent,
                                     int position, ContentSanitizer sanitizer) {
        return new LessonBlock(id, lessonId, kind, sanitizer.sanitize(rawContent), position);
    }
}

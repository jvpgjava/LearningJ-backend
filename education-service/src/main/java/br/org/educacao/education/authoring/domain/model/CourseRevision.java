package br.org.educacao.education.authoring.domain.model;

import br.org.educacao.education.catalog.domain.model.CourseLevel;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Revisão imutável do conteúdo do curso. Restaurar uma revisão nunca
 * sobrescreve o rascunho atual: cria uma nova revisão com os dados
 * restaurados e devolve o curso a DRAFT.
 */
public record CourseRevision(UUID id, UUID courseId, int version, String title,
                             String description, CourseLevel level, Integer workloadHours,
                             String coverUrl, UUID createdBy, Instant createdAt) {

    public CourseRevision {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(createdBy, "createdBy");
        Objects.requireNonNull(createdAt, "createdAt");
        if (title == null || title.isBlank() || title.length() > 200) {
            throw new IllegalArgumentException("title obrigatório com no máximo 200 caracteres");
        }
        if (version < 1) {
            throw new IllegalArgumentException("version começa em 1");
        }
    }
}

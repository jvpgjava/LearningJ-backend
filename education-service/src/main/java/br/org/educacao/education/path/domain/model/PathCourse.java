package br.org.educacao.education.path.domain.model;

import java.util.UUID;

/** Curso numa trilha, com posição e pré-requisito opcional dentro da trilha. */
public record PathCourse(UUID pathId, UUID courseId, int position,
                         UUID prerequisiteCourseId) {
}

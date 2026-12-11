package br.org.educacao.education.catalog.domain.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import org.junit.jupiter.api.Test;

class CourseLifecycleTest {

    @Test
    void fluxoFelizDraftAteArquivado() {
        assertTrue(CourseLifecycle.canTransition(CourseStatus.DRAFT, CourseStatus.IN_REVIEW));
        assertTrue(CourseLifecycle.canTransition(CourseStatus.IN_REVIEW, CourseStatus.APPROVED));
        assertTrue(CourseLifecycle.canTransition(CourseStatus.APPROVED, CourseStatus.PUBLISHED));
        assertTrue(CourseLifecycle.canTransition(CourseStatus.PUBLISHED, CourseStatus.ARCHIVED));
    }

    @Test
    void rejeicaoVoltaAoRascunho() {
        assertTrue(CourseLifecycle.canTransition(CourseStatus.IN_REVIEW, CourseStatus.DRAFT));
    }

    @Test
    void publicarRascunhoDiretoEInvalido() {
        assertFalse(CourseLifecycle.canTransition(CourseStatus.DRAFT, CourseStatus.PUBLISHED));
        assertThrows(ConflictException.class, () ->
                CourseLifecycle.requireTransition(CourseStatus.DRAFT, CourseStatus.PUBLISHED));
    }

    @Test
    void somentePublicadoAceitaMatricula() {
        assertTrue(CourseLifecycle.canEnroll(CourseStatus.PUBLISHED));
        assertFalse(CourseLifecycle.canEnroll(CourseStatus.DRAFT));
        assertFalse(CourseLifecycle.canEnroll(CourseStatus.ARCHIVED));
        assertFalse(CourseLifecycle.canEnroll(CourseStatus.APPROVED));
    }

    @Test
    void somenteRascunhoEEmRevisaoSaoEditaveis() {
        assertTrue(CourseLifecycle.isEditable(CourseStatus.DRAFT));
        assertTrue(CourseLifecycle.isEditable(CourseStatus.IN_REVIEW));
        assertFalse(CourseLifecycle.isEditable(CourseStatus.PUBLISHED));
        assertFalse(CourseLifecycle.isEditable(CourseStatus.APPROVED));
    }
}

package br.org.educacao.education.catalog.domain.model;

import static org.junit.jupiter.api.Assertions.assertThrows;

import br.org.educacao.education.catalog.application.query.CatalogFilter;
import br.org.educacao.education.catalog.application.query.PageResult;
import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.learning.domain.model.Note;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DomainValidationTest {

    @Test
    void cursoRejeitaCoverHttpEDescricaoLonga() {
        UUID id = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class, () -> new Course(id, "java-basico",
                "Java", null, CourseLevel.ALL, null, "http://inseguro/x.png", null,
                CourseStatus.DRAFT, 0));
        assertThrows(IllegalArgumentException.class, () -> new Course(id, "java-basico",
                "Java", "x".repeat(2001), CourseLevel.ALL, null, null, null,
                CourseStatus.DRAFT, 0));
        assertThrows(IllegalArgumentException.class, () -> new Course(id, "java-basico",
                "Java", null, CourseLevel.ALL, 0, null, null, CourseStatus.DRAFT, 0));
        assertThrows(IllegalArgumentException.class, () -> new Course(id, "java-basico",
                "Java", null, null, null, null, null, CourseStatus.DRAFT, 0));
    }

    @Test
    void moduloEAulaValidam() {
        UUID courseId = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,
                () -> new Module(UUID.randomUUID(), courseId, " ", 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new Module(UUID.randomUUID(), courseId, "M", -1, 0));
        assertThrows(NullPointerException.class, () -> new Lesson(UUID.randomUUID(),
                UUID.randomUUID(), "L", 0, null, 0));
        assertThrows(IllegalArgumentException.class, () -> new LessonBlock(UUID.randomUUID(),
                UUID.randomUUID(), BlockKind.TEXT, "x".repeat(20001), 0));
    }

    @Test
    void notaEProgressoValidam() {
        assertThrows(IllegalArgumentException.class, () -> new Note(UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), " ", Instant.now(), Instant.now()));
        assertThrows(IllegalArgumentException.class, () -> new Note(UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), "x".repeat(5001), Instant.now(),
                Instant.now()));
        assertThrows(IllegalArgumentException.class,
                () -> new br.org.educacao.education.learning.domain.model.LessonProgress(
                        UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), -1, false,
                        Instant.now()));
    }

    @Test
    void matriculaConcluida() {
        Enrollment enrollment = new Enrollment(UUID.randomUUID(), UUID.randomUUID(),
                EnrollmentStatus.ACTIVE, Instant.now(), Instant.now());
        assertTrue(enrollment.isCompleted());
        assertTrue(enrollment.isActive());
    }

    @Test
    void filtroEPaginacaoValidam() {
        assertThrows(IllegalArgumentException.class,
                () -> new CatalogFilter(null, null, null, null, "senha"));
        assertThrows(IllegalArgumentException.class,
                () -> new PageResult<>(List.of(), 0, -1, 20));
        assertThrows(IllegalArgumentException.class,
                () -> new PageResult<>(List.of(), 0, 0, 51));
        assertThrows(IllegalArgumentException.class,
                () -> new PageResult<>(List.of(), -1, 0, 20));
    }

    private static void assertTrue(boolean value) {
        org.junit.jupiter.api.Assertions.assertTrue(value);
    }
}

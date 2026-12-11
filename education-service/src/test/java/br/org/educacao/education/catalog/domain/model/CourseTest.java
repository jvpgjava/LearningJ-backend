package br.org.educacao.education.catalog.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class CourseTest {

    @Test
    void cursoValidoECriado() {
        Course course = new Course(UUID.randomUUID(), "java-basico", "Java Básico", CourseStatus.DRAFT);
        assertEquals(CourseStatus.DRAFT, course.status());
    }

    @Test
    void slugInvalidoERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new Course(UUID.randomUUID(), "Java Básico!", "Java Básico", CourseStatus.DRAFT));
    }

    @Test
    void tituloEmBrancoERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new Course(UUID.randomUUID(), "java-basico", " ", CourseStatus.DRAFT));
    }

    @Test
    void slugNuloERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new Course(UUID.randomUUID(), null, "Java Básico", CourseStatus.DRAFT));
    }

    @Test
    void tituloNuloERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new Course(UUID.randomUUID(), "java-basico", null, CourseStatus.DRAFT));
    }

    @Test
    void tituloLongoERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new Course(UUID.randomUUID(), "java-basico", "x".repeat(201), CourseStatus.DRAFT));
    }
}

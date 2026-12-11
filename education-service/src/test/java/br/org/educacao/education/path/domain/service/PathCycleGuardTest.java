package br.org.educacao.education.path.domain.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.org.educacao.education.path.domain.model.PathCourse;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PathCycleGuardTest {

    @Test
    void cadeiaLinearNaoTemCiclo() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        UUID path = UUID.randomUUID();
        assertDoesNotThrow(() -> PathCycleGuard.requireAcyclic(List.of(
                new PathCourse(path, a, 0, null),
                new PathCourse(path, b, 1, a),
                new PathCourse(path, c, 2, b))));
    }

    @Test
    void cicloDiretoERejeitado() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID path = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class, () -> PathCycleGuard.requireAcyclic(
                List.of(new PathCourse(path, a, 0, b),
                        new PathCourse(path, b, 1, a))));
    }

    @Test
    void autoReferenciaERejeitada() {
        UUID a = UUID.randomUUID();
        UUID path = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class, () -> PathCycleGuard.requireAcyclic(
                List.of(new PathCourse(path, a, 0, a))));
    }
}

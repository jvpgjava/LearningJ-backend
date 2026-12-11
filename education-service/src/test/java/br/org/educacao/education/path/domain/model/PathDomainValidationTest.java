package br.org.educacao.education.path.domain.model;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PathDomainValidationTest {

    @Test
    void trilhaEEntregaValidamTitulo() {
        assertThrows(IllegalArgumentException.class,
                () -> new LearningPath(UUID.randomUUID(), "", null, UUID.randomUUID(),
                        PathStatus.DRAFT, Instant.now()));
        assertThrows(IllegalArgumentException.class,
                () -> new ProjectSubmission(UUID.randomUUID(), UUID.randomUUID(),
                        UUID.randomUUID(), "", null,
                        new PortfolioUrl("https://github.com/jvpgjava/p"),
                        SubmissionStatus.SUBMITTED, null, Instant.now(), null));
    }
}

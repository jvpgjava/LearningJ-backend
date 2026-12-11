package br.org.educacao.education.path.adapters.out.persistence;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.education.path.domain.model.LearningPath;
import br.org.educacao.education.path.domain.model.PathStatus;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class JdbcPathStoreExtraTest {

    @Mock
    JdbcTemplate jdbc;

    @Test
    void atualizarTrilha() {
        var store = new JdbcPathStore(jdbc);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        UUID pathId = UUID.randomUUID();
        store.updatePath(new LearningPath(pathId, "Trilha 2", "nova",
                UUID.randomUUID(), PathStatus.PUBLISHED, Instant.now()));
        verify(jdbc).update(anyString(), any(Object[].class));
    }
}

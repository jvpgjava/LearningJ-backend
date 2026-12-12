package br.org.educacao.ai.generation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.ai.generation.adapters.out.persistence.JdbcGenerationStore;
import br.org.educacao.ai.generation.domain.model.GenerationJob;
import br.org.educacao.ai.generation.domain.model.GenerationKind;
import br.org.educacao.ai.generation.domain.model.JobStatus;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

class JdbcGenerationStoreTest {

    @Test
    @SuppressWarnings("unchecked")
    void salvaAtualizaEMapeiaJob() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        JdbcGenerationStore store = new JdbcGenerationStore(jdbc);
        UUID id = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        Instant now = Instant.now();
        GenerationJob job = new GenerationJob(id, owner, GenerationKind.CHALLENGE,
                JobStatus.PENDING_REVIEW, "arrays", "EASY", "JAVA", "generation-v1",
                "offline-structured", "none", true, "{\"title\":\"x\"}", null, null,
                "key", "hash", null, null, null, now, now);
        store.save(job);
        store.update(job);

        ResultSet rs = mock(ResultSet.class, org.mockito.Mockito.withSettings().lenient());
        when(rs.getObject("id")).thenReturn(id);
        when(rs.getObject("owner_id")).thenReturn(owner);
        when(rs.getString("kind")).thenReturn("CHALLENGE");
        when(rs.getString("status")).thenReturn("PENDING_REVIEW");
        when(rs.getString("topic")).thenReturn("arrays");
        when(rs.getString("difficulty")).thenReturn("EASY");
        when(rs.getString("language")).thenReturn("JAVA");
        when(rs.getString("prompt_version")).thenReturn("generation-v1");
        when(rs.getString("provider")).thenReturn("offline-structured");
        when(rs.getString("model")).thenReturn("none");
        when(rs.getBoolean("fallback")).thenReturn(true);
        when(rs.getString("output_json")).thenReturn("{\"title\":\"x\"}");
        when(rs.getString("request_hash")).thenReturn("hash");
        when(rs.getTimestamp("created_at")).thenReturn(Timestamp.from(now));
        when(rs.getTimestamp("updated_at")).thenReturn(Timestamp.from(now));
        ArgumentCaptor<RowMapper<GenerationJob>> mapper = ArgumentCaptor.forClass(RowMapper.class);
        when(jdbc.query(anyString(), mapper.capture(), any(Object[].class)))
                .thenAnswer(invocation -> List.of(mapper.getValue().mapRow(rs, 0)));
        assertTrue(store.findById(id).isPresent());
        assertEquals(JobStatus.PENDING_REVIEW, store.findById(id).orElseThrow().status());
        assertEquals(1, store.listByOwner(owner, 10).size());
        verify(jdbc, org.mockito.Mockito.atLeast(2)).update(anyString(), any(Object[].class));
    }
}

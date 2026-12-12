package br.org.educacao.education.challenge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.education.JdbcTestFixture;
import br.org.educacao.education.challenge.adapters.out.persistence.JdbcChallengeStore;
import br.org.educacao.education.challenge.domain.model.Challenge;
import br.org.educacao.education.challenge.domain.model.ChallengeVersion;
import br.org.educacao.education.challenge.domain.model.ImportedDraft;
import br.org.educacao.education.challenge.domain.model.RunnerJob;
import br.org.educacao.education.challenge.domain.model.Submission;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

class JdbcChallengeStoreTest {

    @Test
    @SuppressWarnings("unchecked")
    void salvaAtualizaEMapeiaEntidades() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        JdbcChallengeStore store = new JdbcChallengeStore(jdbc);
        UUID id = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        Instant now = Instant.now();
        Challenge challenge = new Challenge(id, owner, "DRAFT", 1, null, "NOT_VALIDATED",
                null, null, null, now, now);
        store.saveChallenge(challenge);
        store.updateChallenge(challenge);
        store.saveVersion(new ChallengeVersion(UUID.randomUUID(), id, 1, "Título", "EASY",
                "[]", "[]", "enunciado", "[]", "in", "out", "[]", "{}", "{}", "[]", "[]",
                "O(n)", "[]", "original", 2000, 256, 65536, owner, now));
        Submission submission = new Submission(UUID.randomUUID(), id, 1, owner, "JAVA",
                "class Main {}", "QUEUED", null, null, null, null, null, null, "key", "hash",
                now, now);
        store.saveSubmission(submission);
        store.updateSubmission(submission);
        RunnerJob job = new RunnerJob(UUID.randomUUID(), "SUBMISSION", id, 1, submission.id(),
                "QUEUED", null, now.plusSeconds(600), null, now);
        store.saveRunnerJob(job);
        store.updateRunnerJob(job);
        store.saveImportedDraft(new ImportedDraft(UUID.randomUUID(), owner, UUID.randomUUID(),
                "QUIZ", "{}", null, "DRAFT", null, now));
        when(jdbc.queryForObject(anyString(), any(Class.class), any(Object[].class)))
                .thenReturn(2L);
        assertEquals(2L, store.countQueuedSubmissions(owner));

        Map<String, Object> challengeRow = new HashMap<>();
        challengeRow.put("id", id);
        challengeRow.put("owner_id", owner);
        challengeRow.put("status", "PUBLISHED");
        challengeRow.put("current_version", 1);
        challengeRow.put("published_version", 1);
        challengeRow.put("validation_status", "PASSED");
        challengeRow.put("validated_version", 1);
        challengeRow.put("created_at", now);
        challengeRow.put("updated_at", now);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(JdbcTestFixture.oneRow(challengeRow));
        assertTrue(store.findChallenge(id).isPresent());
        assertEquals("PUBLISHED", store.findChallenge(id).orElseThrow().status());
        assertEquals(1, store.listPublished(10).size());
        assertEquals(1, store.listByOwner(owner, 10).size());
        verify(jdbc, atLeast(8)).update(anyString(), any(Object[].class));
    }
}

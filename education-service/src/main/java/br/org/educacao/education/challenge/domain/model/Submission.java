package br.org.educacao.education.challenge.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Submission(UUID id, UUID challengeId, int challengeVersion, UUID userId,
                         String language, String code, String status, String verdict,
                         String stdout, String stderr, Long runtimeMs, Long memoryKb,
                         String testResultsJson, String idempotencyKey, String requestHash,
                         Instant createdAt, Instant updatedAt) {

    public Submission running(Instant now) {
        return new Submission(id, challengeId, challengeVersion, userId, language, code,
                "RUNNING", verdict, stdout, stderr, runtimeMs, memoryKb, testResultsJson,
                idempotencyKey, requestHash, createdAt, now);
    }

    public Submission completed(String newVerdict, String out, String err, Long runtime,
                                Long memory, String testResults, Instant now) {
        return new Submission(id, challengeId, challengeVersion, userId, language, code,
                "COMPLETED", newVerdict, out, err, runtime, memory, testResults,
                idempotencyKey, requestHash, createdAt, now);
    }
}

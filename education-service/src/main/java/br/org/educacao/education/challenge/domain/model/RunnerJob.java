package br.org.educacao.education.challenge.domain.model;

import java.time.Instant;
import java.util.UUID;

public record RunnerJob(UUID jobRef, String purpose, UUID challengeId, int challengeVersion,
                        UUID submissionId, String status, String resultHash,
                        Instant expiresAt, Instant claimedAt, Instant createdAt) {

    public RunnerJob claimed(Instant now) {
        return new RunnerJob(jobRef, purpose, challengeId, challengeVersion, submissionId,
                "CLAIMED", resultHash, expiresAt, claimedAt == null ? now : claimedAt, createdAt);
    }

    public RunnerJob completed(String hash) {
        return new RunnerJob(jobRef, purpose, challengeId, challengeVersion, submissionId,
                "COMPLETED", hash, expiresAt, claimedAt, createdAt);
    }
}

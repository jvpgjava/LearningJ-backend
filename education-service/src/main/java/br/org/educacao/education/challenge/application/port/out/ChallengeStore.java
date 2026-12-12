package br.org.educacao.education.challenge.application.port.out;

import br.org.educacao.education.challenge.domain.model.Challenge;
import br.org.educacao.education.challenge.domain.model.ChallengeVersion;
import br.org.educacao.education.challenge.domain.model.ImportedDraft;
import br.org.educacao.education.challenge.domain.model.RunnerJob;
import br.org.educacao.education.challenge.domain.model.Submission;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChallengeStore {

    void saveChallenge(Challenge challenge);

    void updateChallenge(Challenge challenge);

    Optional<Challenge> findChallenge(UUID id);

    List<Challenge> listPublished(int limit);

    List<Challenge> listByOwner(UUID ownerId, int limit);

    void saveVersion(ChallengeVersion version);

    Optional<ChallengeVersion> findVersion(UUID challengeId, int version);

    void saveSubmission(Submission submission);

    void updateSubmission(Submission submission);

    Optional<Submission> findSubmission(UUID id);

    Optional<Submission> findSubmissionByIdempotency(UUID userId, String idempotencyKey);

    List<Submission> listSubmissionsByUser(UUID userId, int limit);

    long countQueuedSubmissions(UUID userId);

    void saveRunnerJob(RunnerJob job);

    void updateRunnerJob(RunnerJob job);

    Optional<RunnerJob> findRunnerJob(UUID jobRef);

    void saveImportedDraft(ImportedDraft draft);

    Optional<ImportedDraft> findImportedDraftByGenerationJob(UUID generationJobId);

    List<ImportedDraft> listImportedDrafts(UUID ownerId, int limit);
}

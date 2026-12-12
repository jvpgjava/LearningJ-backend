package br.org.educacao.education.challenge.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Versão imutável do desafio. {@code hiddenTestsJson} e
 * {@code referenceSolutionJson} são privados: nunca entram em DTO de aluno.
 */
public record ChallengeVersion(UUID id, UUID challengeId, int version, String title,
                               String difficulty, String tagsJson, String objectivesJson,
                               String statement, String constraintsJson, String inputContract,
                               String outputContract, String examplesJson, String starterCodeJson,
                               String referenceSolutionJson, String publicTestsJson,
                               String hiddenTestsJson, String expectedComplexity, String hintsJson,
                               String rationale, int timeLimitMs, int memoryLimitMb,
                               int maxCodeBytes, UUID createdBy, Instant createdAt) {
}

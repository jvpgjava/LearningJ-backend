package br.org.educacao.ai.quota.domain.model;

import java.time.Instant;
import java.util.UUID;

public record QuotaPolicy(long dailyTokenBudget, long dailyRequestBudget,
                          int maxConcurrentPerUser, int maxOutputTokens,
                          Instant updatedAt, UUID updatedBy) {

    public QuotaPolicy {
        if (dailyTokenBudget < 1 || dailyRequestBudget < 1
                || maxConcurrentPerUser < 1 || maxConcurrentPerUser > 20
                || maxOutputTokens < 64 || maxOutputTokens > 8192) {
            throw new IllegalArgumentException("política de quota fora dos limites");
        }
    }
}

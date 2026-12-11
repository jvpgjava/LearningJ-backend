package br.org.educacao.identity.access.domain.model;

import java.time.Instant;

public record AccessDecision(boolean allowed, String reason, long revision, Instant expiresAt) {

    public static AccessDecision deny(String reason, long revision) {
        return new AccessDecision(false, reason, revision, null);
    }

    public static AccessDecision allow(String reason, long revision, Instant expiresAt) {
        return new AccessDecision(true, reason, revision, expiresAt);
    }
}

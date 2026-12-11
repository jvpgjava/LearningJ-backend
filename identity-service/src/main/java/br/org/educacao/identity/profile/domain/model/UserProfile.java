package br.org.educacao.identity.profile.domain.model;

import java.util.Objects;
import java.util.UUID;

public record UserProfile(UUID id, String issuer, String subject, String displayName, ProfileStatus status) {

    public UserProfile {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(status, "status");
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("issuer obrigatório");
        }
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("subject obrigatório");
        }
        if (displayName != null && displayName.length() > 120) {
            throw new IllegalArgumentException("displayName com no máximo 120 caracteres");
        }
    }
}

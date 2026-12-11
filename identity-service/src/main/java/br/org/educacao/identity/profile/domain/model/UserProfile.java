package br.org.educacao.identity.profile.domain.model;

import java.util.Objects;
import java.util.UUID;

public record UserProfile(UUID id, String issuer, String subject, String displayName,
                         ProfileStatus status, long accessRevision) {

    public UserProfile(UUID id, String issuer, String subject, String displayName, ProfileStatus status) {
        this(id, issuer, subject, displayName, status, 0L);
    }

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

    public boolean isSuspended() {
        return status == ProfileStatus.SUSPENDED;
    }

    public boolean isDeleted() {
        return status == ProfileStatus.DELETED;
    }

    public boolean isBlocked() {
        return status != ProfileStatus.ACTIVE;
    }

    public UserProfile suspend() {
        return new UserProfile(id, issuer, subject, displayName, ProfileStatus.SUSPENDED, accessRevision);
    }

    public UserProfile reactivate() {
        return new UserProfile(id, issuer, subject, displayName, ProfileStatus.ACTIVE, accessRevision);
    }

    public UserProfile rename(String newDisplayName) {
        return new UserProfile(id, issuer, subject, newDisplayName, status, accessRevision);
    }

    public UserProfile erase() {
        return new UserProfile(id, issuer, subject, "Usuário removido", ProfileStatus.DELETED, accessRevision);
    }
}

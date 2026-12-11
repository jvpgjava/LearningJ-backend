package br.org.educacao.identity.profile.adapters.out.persistence.entity;

import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_profile")
public class UserProfileEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 512)
    private String issuer;

    @Column(nullable = false, length = 512)
    private String subject;

    @Column(name = "display_name", length = 120)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ProfileStatus status;

    @Column(name = "access_revision", nullable = false)
    private long accessRevision;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected UserProfileEntity() {
    }

    public UserProfileEntity(UUID id, String issuer, String subject, String displayName,
                             ProfileStatus status, long accessRevision) {
        this.id = id;
        this.issuer = issuer;
        this.subject = subject;
        this.displayName = displayName;
        this.status = status;
        this.accessRevision = accessRevision;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getIssuer() {
        return issuer;
    }

    public String getSubject() {
        return subject;
    }

    public String getDisplayName() {
        return displayName;
    }

    public ProfileStatus getStatus() {
        return status;
    }

    public long getAccessRevision() {
        return accessRevision;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public void setStatus(ProfileStatus status) {
        this.status = status;
    }

    public void setAccessRevision(long accessRevision) {
        this.accessRevision = accessRevision;
    }
}

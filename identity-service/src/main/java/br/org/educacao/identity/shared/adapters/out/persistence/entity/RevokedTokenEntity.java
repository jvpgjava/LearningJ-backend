package br.org.educacao.identity.shared.adapters.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "revoked_token")
public class RevokedTokenEntity {

    @Id
    private String jti;

    @Column(nullable = false, length = 512)
    private String subject;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected RevokedTokenEntity() {
    }

    public RevokedTokenEntity(String jti, String subject, Instant expiresAt) {
        this.jti = jti;
        this.subject = subject;
        this.expiresAt = expiresAt;
    }

    public String getJti() {
        return jti;
    }

    public String getSubject() {
        return subject;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}

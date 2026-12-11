package br.org.educacao.identity.shared.adapters.out.persistence;

import br.org.educacao.identity.shared.adapters.out.persistence.entity.RevokedTokenEntity;
import br.org.educacao.identity.shared.adapters.out.persistence.repository.RevokedTokenJpaRepository;
import br.org.educacao.identity.shared.application.port.out.RevokedTokenRepository;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class RevokedTokenRepositoryAdapter implements RevokedTokenRepository {

    private final RevokedTokenJpaRepository jpa;

    public RevokedTokenRepositoryAdapter(RevokedTokenJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public boolean isRevoked(String jti) {
        return jti != null && jpa.existsById(jti);
    }

    @Override
    public void revoke(String jti, String subject, Instant expiresAt) {
        jpa.save(new RevokedTokenEntity(jti, subject, expiresAt));
    }
}

package br.org.educacao.identity.shared.application.port.out;

import java.time.Instant;

public interface RevokedTokenRepository {

    boolean isRevoked(String jti);

    void revoke(String jti, String subject, Instant expiresAt);
}

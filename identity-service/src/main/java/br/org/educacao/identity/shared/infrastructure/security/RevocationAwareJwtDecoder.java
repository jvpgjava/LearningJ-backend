package br.org.educacao.identity.shared.infrastructure.security;

import br.org.educacao.identity.shared.application.port.out.RevokedTokenRepository;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/**
 * Decora o decodificador OIDC com a verificação de revogação local.
 * Falha fechada: se a base de revogação estiver indisponível, o token é
 * recusado em vez de aceito sem verificação.
 */
public class RevocationAwareJwtDecoder implements JwtDecoder {

    private final JwtDecoder delegate;
    private final RevokedTokenRepository revokedTokens;

    public RevocationAwareJwtDecoder(JwtDecoder delegate, RevokedTokenRepository revokedTokens) {
        this.delegate = delegate;
        this.revokedTokens = revokedTokens;
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        Jwt jwt = delegate.decode(token);
        String jti = jwt.getId();
        if (jti == null || jti.isBlank()) {
            throw new JwtException("token sem jti");
        }
        boolean revoked;
        try {
            revoked = revokedTokens.isRevoked(jti);
        } catch (RuntimeException e) {
            throw new JwtException("verificação de revogação indisponível", e);
        }
        if (revoked) {
            throw new JwtException("token revogado");
        }
        return jwt;
    }
}

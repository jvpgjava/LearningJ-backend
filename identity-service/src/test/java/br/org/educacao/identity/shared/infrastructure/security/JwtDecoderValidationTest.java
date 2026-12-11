package br.org.educacao.identity.shared.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.org.educacao.identity.shared.application.port.out.RevokedTokenRepository;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class JwtDecoderValidationTest {

    private static final String ISSUER = "https://idp.test/realms/learningj";
    private static final String AUDIENCE = "learningj-identity";

    private static KeyPair keyPair;
    private static RevocationAwareJwtDecoder decoder;

    @BeforeAll
    static void setup() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
        NimbusJwtDecoder delegate = NimbusJwtDecoder
                .withPublicKey((RSAPublicKey) keyPair.getPublic()).build();
        OAuth2TokenValidator<Jwt> audienceValidator =
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                        aud -> aud != null && aud.contains(AUDIENCE));
        delegate.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(ISSUER), audienceValidator));
        RevokedTokenRepository revoked = Mockito.mock(RevokedTokenRepository.class);
        Mockito.when(revoked.isRevoked("jti-revogado")).thenReturn(true);
        decoder = new RevocationAwareJwtDecoder(delegate, revoked);
    }

    private String sign(String issuer, String audience, String jti, Instant expiresAt) throws Exception {
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject("sub-1")
                .audience(audience)
                .issueTime(Date.from(Instant.now().minusSeconds(60)))
                .expirationTime(Date.from(expiresAt));
        if (jti != null) {
            builder.jwtID(jti);
        }
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("k1").build(), builder.build());
        jwt.sign(new RSASSASigner(keyPair.getPrivate()));
        return jwt.serialize();
    }

    @Test
    void tokenValidoDecodifica() throws Exception {
        Jwt jwt = decoder.decode(sign(ISSUER, AUDIENCE, "jti-1", Instant.now().plusSeconds(600)));
        assertEquals("sub-1", jwt.getSubject());
    }

    @Test
    void issuerIncorretoRejeitado() throws Exception {
        String token = sign("https://idp.malicioso.test/realms/learningj", AUDIENCE,
                "jti-1", Instant.now().plusSeconds(600));
        assertThrows(JwtException.class, () -> decoder.decode(token));
    }

    @Test
    void audienceIncorretaRejeitada() throws Exception {
        String token = sign(ISSUER, "outra-audience", "jti-1", Instant.now().plusSeconds(600));
        assertThrows(JwtException.class, () -> decoder.decode(token));
    }

    @Test
    void tokenExpiradoRejeitado() throws Exception {
        String token = sign(ISSUER, AUDIENCE, "jti-1", Instant.now().minusSeconds(60));
        assertThrows(JwtException.class, () -> decoder.decode(token));
    }

    @Test
    void sessaoRevogadaRejeitada() throws Exception {
        String token = sign(ISSUER, AUDIENCE, "jti-revogado", Instant.now().plusSeconds(600));
        assertThrows(JwtException.class, () -> decoder.decode(token));
    }

    @Test
    void tokenSemJtiRejeitado() throws Exception {
        String token = sign(ISSUER, AUDIENCE, null, Instant.now().plusSeconds(600));
        assertThrows(JwtException.class, () -> decoder.decode(token));
    }
}

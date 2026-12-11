package br.org.educacao.education.adapters.in.web.v1;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class ActorResolverTest {

    @Test
    void extraiSubjectComoUuid() {
        UUID id = UUID.randomUUID();
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject(id.toString())
                .claim("scope", "openid").build();
        assertEquals(id, ActorResolver.currentUserId(new JwtAuthenticationToken(jwt)));
    }

    @Test
    void subjectInvalidoFalha() {
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject("nao-uuid")
                .claim("scope", "openid").build();
        assertThrows(IllegalArgumentException.class,
                () -> ActorResolver.currentUserId(new JwtAuthenticationToken(jwt)));
    }

    @Test
    void semAutenticacaoFalha() {
        assertThrows(IllegalArgumentException.class, () -> ActorResolver.currentUserId(null));
    }
}

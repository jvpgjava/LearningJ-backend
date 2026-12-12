package br.org.educacao.knowledge.adapters.in.web.v1;

import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Extrai o subject do JWT como UUID do ator. O `sub` é o ID interno estável. */
public final class ActorResolver {

    private ActorResolver() {
    }

    public static UUID currentUserId(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            return parseSubject(jwtAuth.getToken().getSubject());
        }
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return parseSubject(jwt.getSubject());
        }
        throw new IllegalArgumentException("identidade do ator ausente");
    }

    private static UUID parseSubject(String subject) {
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("subject ausente no token");
        }
        try {
            return UUID.fromString(subject);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("subject não é UUID");
        }
    }
}

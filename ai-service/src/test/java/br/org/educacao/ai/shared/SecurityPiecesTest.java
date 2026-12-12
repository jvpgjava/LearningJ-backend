package br.org.educacao.ai.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.ai.adapters.in.web.v1.ActorResolver;
import br.org.educacao.ai.shared.infrastructure.security.InternalServiceAuthFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class SecurityPiecesTest {

    @Test
    void actorResolverExtraiSubject() {
        UUID actor = UUID.randomUUID();
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none")
                .subject(actor.toString()).build();
        assertEquals(actor, ActorResolver.currentUserId(new JwtAuthenticationToken(jwt)));
        assertEquals(actor, ActorResolver.currentUserId(
                new TestingAuthenticationToken(jwt, null)));
        assertThrows(IllegalArgumentException.class,
                () -> ActorResolver.currentUserId(null));
        Jwt invalido = Jwt.withTokenValue("token").header("alg", "none")
                .subject("nao-uuid").build();
        assertThrows(IllegalArgumentException.class,
                () -> ActorResolver.currentUserId(new JwtAuthenticationToken(invalido)));
    }

    @Test
    void filtroInternoExigeTokenValido() throws Exception {
        InternalServiceAuthFilter filter = new InternalServiceAuthFilter("segredo");
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        when(request.getRequestURI()).thenReturn("/internal/v1/retrieval");
        StringWriter body = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(body));
        when(request.getHeader("X-Service-Token")).thenReturn("errado");
        filter.doFilter(request, response, chain);
        verify(response).setStatus(401);

        HttpServletRequest ok = mock(HttpServletRequest.class);
        when(ok.getRequestURI()).thenReturn("/internal/v1/retrieval");
        when(ok.getHeader("X-Service-Token")).thenReturn("segredo");
        filter.doFilter(ok, response, chain);
        verify(chain).doFilter(ok, response);
        assertEquals("service",
                SecurityContextHolder.getContext().getAuthentication().getPrincipal());
        SecurityContextHolder.clearContext();

        HttpServletRequest publicRequest = mock(HttpServletRequest.class);
        when(publicRequest.getRequestURI()).thenReturn("/api/v1/ai/conversations");
        filter.doFilter(publicRequest, response, chain);
        verify(chain).doFilter(publicRequest, response);

        InternalServiceAuthFilter semToken = new InternalServiceAuthFilter("");
        HttpServletResponse response2 = mock(HttpServletResponse.class);
        when(response2.getWriter()).thenReturn(new PrintWriter(new StringWriter()));
        semToken.doFilter(ok, response2, chain);
        verify(response2).setStatus(401);
    }
}

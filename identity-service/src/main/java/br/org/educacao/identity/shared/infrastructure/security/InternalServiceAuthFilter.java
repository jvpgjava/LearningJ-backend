package br.org.educacao.identity.shared.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Autenticação serviço-a-serviço para /internal/** com token compartilhado
 * (INTERNAL_SERVICE_TOKEN, fora do Git). Comparação em tempo constante.
 * Sem token configurado, nenhuma chamada interna é aceita (fail-closed).
 * Vive apenas dentro da cadeia de segurança (SecurityConfig): não é um
 * @Component, para não ser registrado também como filtro de servlet — o
 * registro duplo faz o OncePerRequestFilter pular a segunda execução e a
 * autenticação ser descartada pelo SecurityContextHolderFilter.
 */
public class InternalServiceAuthFilter extends OncePerRequestFilter {

    private final String serviceToken;

    public InternalServiceAuthFilter(String serviceToken) {
        this.serviceToken = serviceToken;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!request.getRequestURI().startsWith("/internal/")) {
            filterChain.doFilter(request, response);
            return;
        }
        String presented = request.getHeader("X-Service-Token");
        if (serviceToken == null || serviceToken.isBlank()
                || presented == null || !constantTimeEquals(serviceToken, presented)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/problem+json");
            response.getWriter().write(
                    "{\"type\":\"about:blank\",\"title\":\"Não autenticado\","
                            + "\"status\":401,\"code\":\"unauthorized\"}");
            return;
        }
        SecurityContextHolder.getContext().setAuthentication(
                new PreAuthenticatedAuthenticationToken("service", "service",
                        List.of(new SimpleGrantedAuthority("SERVICE"))));
        filterChain.doFilter(request, response);
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        byte[] expectedBytes = expected.getBytes(StandardCharsets.UTF_8);
        byte[] actualBytes = actual.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expectedBytes, actualBytes);
    }
}

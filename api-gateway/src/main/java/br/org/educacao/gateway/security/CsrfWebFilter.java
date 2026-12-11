package br.org.educacao.gateway.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.server.csrf.CookieServerCsrfTokenRepository;
import org.springframework.security.web.server.csrf.ServerCsrfTokenRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * CSRF apenas para requisições autenticadas por cookie de sessão (BFF/web):
 * métodos mutáveis em /bff/** e /api/v1/** exigem o token do header
 * X-CSRF-TOKEN igual ao do cookie XSRF-TOKEN. Bearer mobile não usa CSRF.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class CsrfWebFilter implements WebFilter {

    static final String CSRF_HEADER = "X-CSRF-TOKEN";
    static final String SESSION_COOKIE = "LEARNINGJ_SESSION";

    private static final Set<HttpMethod> MUTATING = Set.of(
            HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE);

    private final ServerCsrfTokenRepository tokenRepository =
            CookieServerCsrfTokenRepository.withHttpOnlyFalse();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        var request = exchange.getRequest();
        if (!MUTATING.contains(request.getMethod())) {
            return chain.filter(exchange);
        }
        String path = request.getPath().value();
        if (!path.startsWith("/bff/") && !path.startsWith("/api/v1/")) {
            return chain.filter(exchange);
        }
        if (request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION) != null) {
            return chain.filter(exchange);
        }
        if (request.getCookies().getFirst(SESSION_COOKIE) == null) {
            return chain.filter(exchange);
        }
        String presented = request.getHeaders().getFirst(CSRF_HEADER);
        return tokenRepository.loadToken(exchange)
                .flatMap(token -> {
                    if (presented != null && constantTimeEquals(token.getToken(), presented)) {
                        return chain.filter(exchange);
                    }
                    return forbidden(exchange);
                })
                .switchIfEmpty(forbidden(exchange));
    }

    private Mono<Void> forbidden(ServerWebExchange exchange) {
        byte[] body = ("{\"type\":\"about:blank\",\"title\":\"CSRF inválido\","
                + "\"status\":403,\"detail\":\"CSRF inválido\",\"code\":\"csrf_invalid\"}")
                .getBytes(StandardCharsets.UTF_8);
        exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return exchange.getResponse().writeWith(
                Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }
}

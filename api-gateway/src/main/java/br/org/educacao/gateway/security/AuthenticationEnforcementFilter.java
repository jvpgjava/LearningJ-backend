package br.org.educacao.gateway.security;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Exige autenticação para toda rota existente que não seja pública.
 * É GlobalFilter, portanto só executa quando há rota casada: caminhos
 * desconhecidos continuam 404, sem vazar a existência de autenticação.
 */
@Component
public class AuthenticationEnforcementFilter implements GlobalFilter, Ordered {

    private static final Set<String> PUBLIC_PATHS = Set.of("/bff/login", "/bff/csrf");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (PUBLIC_PATHS.contains(path)) {
            return chain.filter(exchange);
        }
        return authenticated(exchange)
                .flatMap(auth -> chain.filter(exchange))
                .switchIfEmpty(unauthorized(exchange));
    }

    /**
     * Resolve a autenticação do contexto reativo de segurança (onde a cadeia
     * de segurança a publica) e, como fallback, do principal do exchange.
     * {@code exchange.getPrincipal()} sozinho não enxerga autenticações
     * injetadas apenas no contexto reativo (ex.: mockJwt nos testes).
     */
    private Mono<Authentication> authenticated(ServerWebExchange exchange) {
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .filter(Authentication::isAuthenticated)
                .switchIfEmpty(exchange.getPrincipal()
                        .cast(Authentication.class)
                        .filter(Authentication::isAuthenticated));
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        byte[] body = ("{\"type\":\"about:blank\",\"title\":\"Não autenticado\","
                + "\"status\":401,\"detail\":\"Não autenticado\",\"code\":\"unauthorized\","
                + "\"traceId\":\"" + UUID.randomUUID() + "\"}")
                .getBytes(StandardCharsets.UTF_8);
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}

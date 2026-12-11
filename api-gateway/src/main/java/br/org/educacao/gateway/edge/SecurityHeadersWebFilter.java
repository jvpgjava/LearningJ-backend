package br.org.educacao.gateway.edge;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Cabeçalhos de segurança em todas as respostas (inclusive erros):
 * CSP, HSTS, nosniff, referrer e permissions policy. Valores por ambiente.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 6)
public class SecurityHeadersWebFilter implements WebFilter {

    private final String csp;
    private final String hsts;

    public SecurityHeadersWebFilter(
            @Value("${learningj.security.csp:default-src 'self'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'; object-src 'none'}") String csp,
            @Value("${learningj.security.hsts:max-age=31536000; includeSubDomains}") String hsts) {
        this.csp = csp;
        this.hsts = hsts;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        exchange.getResponse().beforeCommit(() -> {
            var headers = exchange.getResponse().getHeaders();
            headers.set("Content-Security-Policy", csp);
            headers.set("Strict-Transport-Security", hsts);
            headers.set("X-Content-Type-Options", "nosniff");
            headers.set("Referrer-Policy", "no-referrer");
            headers.set("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
            return Mono.empty();
        });
        return chain.filter(exchange);
    }
}

package br.org.educacao.gateway.edge;

import java.util.Set;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Remove cabeçalhos de identidade fornecidos pelo cliente antes do proxy:
 * o upstream só confia no que o gateway (ou o IdP) estabelece. Inclui o
 * token de serviço interno, que nunca pode vir do cliente.
 */
@Component
public class StripIdentityHeadersFilter implements GlobalFilter, Ordered {

    static final Set<String> STRIPPED_HEADERS = Set.of(
            "X-User-Id", "X-User-Subject", "X-User-Roles", "X-Forwarded-User",
            "X-Actor-Id", "X-Internal-User", "X-Service-Token");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return chain.filter(exchange.mutate()
                .request(builder -> builder.headers(headers ->
                        STRIPPED_HEADERS.forEach(headers::remove)))
                .build());
    }

    @Override
    public int getOrder() {
        return -200;
    }
}

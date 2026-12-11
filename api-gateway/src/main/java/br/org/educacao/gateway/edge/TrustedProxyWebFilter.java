package br.org.educacao.gateway.edge;

import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Remove cabeçalhos de encaminhamento vindos de clientes não confiáveis
 * (spoofing de IP/host): só o proxy confiável (Nginx) pode fornecê-los.
 * Sem isso, rate limiting por IP e logs seriam falsificáveis.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TrustedProxyWebFilter implements WebFilter {

    private static final Set<String> FORWARDED_HEADERS = Set.of(
            "X-Forwarded-For", "X-Forwarded-Host",
            "X-Forwarded-Proto", "X-Forwarded-Prefix", "Forwarded");

    private final List<String> trustedProxies;

    public TrustedProxyWebFilter(
            @Value("${learningj.trusted-proxies:127.0.0.1,::1}") List<String> trustedProxies) {
        this.trustedProxies = trustedProxies;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        var remote = exchange.getRequest().getRemoteAddress();
        String remoteHost = remote == null ? null : remote.getAddress().getHostAddress();
        if (remoteHost == null || !trustedProxies.contains(remoteHost)) {
            return chain.filter(exchange.mutate()
                    .request(builder -> builder.headers(headers ->
                            FORWARDED_HEADERS.forEach(headers::remove)))
                    .build());
        }
        return chain.filter(exchange);
    }
}

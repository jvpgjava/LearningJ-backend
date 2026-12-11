package br.org.educacao.gateway.admission;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Rate limit por IP, subject ou rota (chave configurável). 429 com
 * Retry-After quando excedido. Redis indisponível: fail-closed para
 * operações sensíveis (failClosed=true), fail-open caso contrário.
 */
@Component
public class RateLimitGatewayFilterFactory
        extends AbstractGatewayFilterFactory<RateLimitGatewayFilterFactory.Config> {

    private final RateLimitStore store;

    public RateLimitGatewayFilterFactory(RateLimitStore store) {
        super(Config.class);
        this.store = store;
    }

    @Override
    public List<String> shortcutFieldOrder() {
        return List.of("limit", "windowSeconds", "key", "failClosed");
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> resolveKey(exchange, config)
                .flatMap(key -> store.tryConsume(key, config.limit(),
                                Duration.ofSeconds(config.windowSeconds()))
                        .map(allowed -> new RateLimitOutcome(allowed, key, null))
                        .onErrorResume(e -> Mono.just(
                                new RateLimitOutcome(!config.failClosed(), key, e))))
                .flatMap(outcome -> {
                    if (outcome.allowed()) {
                        return chain.filter(exchange);
                    }
                    return tooManyRequests(exchange, config);
                });
    }

    private Mono<String> resolveKey(ServerWebExchange exchange, Config config) {
        return switch (config.key()) {
            case SUBJECT -> exchange.getPrincipal()
                    .map(p -> "subject:" + p.getName())
                    .defaultIfEmpty("subject:anonymous");
            case ROUTE -> Mono.just("route:" + routeId(exchange));
            case SUBJECT_ROUTE -> exchange.getPrincipal()
                    .map(p -> "subject:" + p.getName() + ":route:" + routeId(exchange))
                    .defaultIfEmpty("subject:anonymous:route:" + routeId(exchange));
            default -> Mono.just("ip:" + clientIp(exchange) + ":route:" + routeId(exchange));
        };
    }

    private String routeId(ServerWebExchange exchange) {
        var route = exchange.getAttribute(
                org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        return route == null ? "unknown" : ((org.springframework.cloud.gateway.route.Route) route).getId();
    }

    static String clientIp(ServerWebExchange exchange) {
        String forwarded = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",", 2)[0].trim();
        }
        var remote = exchange.getRequest().getRemoteAddress();
        return remote == null ? "unknown" : remote.getAddress().getHostAddress();
    }

    private Mono<Void> tooManyRequests(ServerWebExchange exchange, Config config) {
        byte[] body = ("{\"type\":\"about:blank\",\"title\":\"Muitas requisições\","
                + "\"status\":429,\"detail\":\"Limite de requisições excedido\","
                + "\"code\":\"rate_limited\"}").getBytes(StandardCharsets.UTF_8);
        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        exchange.getResponse().getHeaders().set(HttpHeaders.RETRY_AFTER,
                String.valueOf(config.windowSeconds()));
        return exchange.getResponse().writeWith(
                Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
    }

    private record RateLimitOutcome(boolean allowed, String key, Throwable error) {
    }

    public enum KeyType {
        IP, SUBJECT, ROUTE, SUBJECT_ROUTE
    }

    public record Config(int limit, int windowSeconds, KeyType key, boolean failClosed) {
        public Config {
            if (limit <= 0) {
                throw new IllegalArgumentException("limit deve ser positivo");
            }
            if (windowSeconds <= 0) {
                throw new IllegalArgumentException("windowSeconds deve ser positivo");
            }
        }
    }
}

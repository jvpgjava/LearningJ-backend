package br.org.educacao.gateway.admission;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Limite de concorrência por rota (semáforo por instância). Saturado
 * responde 503 com Retry-After em vez de enfileirar sem limite.
 */
@Component
public class ConcurrencyLimitGatewayFilterFactory
        extends AbstractGatewayFilterFactory<ConcurrencyLimitGatewayFilterFactory.Config> {

    private final ConcurrentHashMap<String, Semaphore> semaphores = new ConcurrentHashMap<>();

    public ConcurrencyLimitGatewayFilterFactory() {
        super(Config.class);
    }

    @Override
    public List<String> shortcutFieldOrder() {
        return List.of("maxConcurrent");
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            var route = exchange.getAttribute(
                    org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
            String routeId = route == null ? "unknown"
                    : ((org.springframework.cloud.gateway.route.Route) route).getId();
            Semaphore semaphore = semaphores.computeIfAbsent(routeId,
                    id -> new Semaphore(config.maxConcurrent()));
            if (!semaphore.tryAcquire()) {
                byte[] body = ("{\"type\":\"about:blank\",\"title\":\"Serviço indisponível\","
                        + "\"status\":503,\"detail\":\"Concorrência máxima atingida\","
                        + "\"code\":\"concurrency_limited\"}").getBytes(StandardCharsets.UTF_8);
                exchange.getResponse().setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
                exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
                exchange.getResponse().getHeaders().set(HttpHeaders.RETRY_AFTER, "5");
                return exchange.getResponse().writeWith(
                        Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
            }
            return chain.filter(exchange).doFinally(signal -> semaphore.release());
        };
    }

    public record Config(int maxConcurrent) {
        public Config {
            if (maxConcurrent <= 0) {
                throw new IllegalArgumentException("maxConcurrent deve ser positivo");
            }
        }
    }
}

package br.org.educacao.gateway.admission;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Quota de login/logout (BFF): 5 tentativas/minuto por IP. Endpoints BFF
 * são controllers locais, fora do roteamento, por isso o limite vive aqui.
 * Redis indisponível nega (fail-closed): login é operação sensível.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class BffRateLimitWebFilter implements WebFilter {

    private final RateLimitStore store;
    private final int loginLimit;
    private final int loginWindowSeconds;

    public BffRateLimitWebFilter(RateLimitStore store,
                                 @Value("${learningj.rate-limit.login-per-minute:5}") int loginLimit,
                                 @Value("${learningj.rate-limit.login-window-seconds:60}") int loginWindowSeconds) {
        this.store = store;
        this.loginLimit = loginLimit;
        this.loginWindowSeconds = loginWindowSeconds;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (!path.equals("/bff/login") && !path.equals("/bff/logout")) {
            return chain.filter(exchange);
        }
        String key = "login:ip:" + RateLimitGatewayFilterFactory.clientIp(exchange);
        // Fail-closed só para falha do store: erro ao consumir a quota
        // nega (429). Erros downstream (ex.: 400 do controller) não
        // podem ser mascarados como rate limit — por isso o
        // onErrorResume fica restrito ao tryConsume, e não à cadeia.
        return store.tryConsume(key, loginLimit, Duration.ofSeconds(loginWindowSeconds))
                .onErrorResume(e -> Mono.just(false))
                .flatMap(allowed -> allowed ? chain.filter(exchange) : tooManyRequests(exchange));
    }

    private Mono<Void> tooManyRequests(ServerWebExchange exchange) {
        byte[] body = ("{\"type\":\"about:blank\",\"title\":\"Muitas requisições\","
                + "\"status\":429,\"detail\":\"Limite de tentativas de login excedido\","
                + "\"code\":\"rate_limited\"}").getBytes(StandardCharsets.UTF_8);
        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        exchange.getResponse().getHeaders().set(HttpHeaders.RETRY_AFTER,
                String.valueOf(loginWindowSeconds));
        return exchange.getResponse().writeWith(
                Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
    }
}

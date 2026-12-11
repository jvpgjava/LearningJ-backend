package br.org.educacao.gateway.edge;

import java.util.UUID;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Request ID: propaga o recebido ou gera um novo; vai para a resposta e
 * para os logs/tracing (atributo de exchange).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class RequestIdWebFilter implements WebFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String REQUEST_ID_ATTRIBUTE = "requestId";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String requestId = exchange.getRequest().getHeaders().getFirst(REQUEST_ID_HEADER);
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString();
        }
        String finalRequestId = requestId;
        exchange.getAttributes().put(REQUEST_ID_ATTRIBUTE, finalRequestId);
        exchange.getResponse().beforeCommit(() -> {
            exchange.getResponse().getHeaders().set(REQUEST_ID_HEADER, finalRequestId);
            return Mono.empty();
        });
        return chain.filter(exchange.mutate()
                .request(builder -> builder.header(REQUEST_ID_HEADER, finalRequestId))
                .build());
    }
}

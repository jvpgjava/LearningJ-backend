package br.org.educacao.gateway.edge;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * SSE sem buffering indevido: respostas text/event-stream recebem
 * X-Accel-Buffering: no e Cache-Control: no-cache, sem acumular o fluxo.
 * O cancelamento do cliente propaga e libera o upstream (reativo).
 */
@Component
public class SseHeadersFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        exchange.getResponse().beforeCommit(() -> {
            MediaType contentType = exchange.getResponse().getHeaders().getContentType();
            if (contentType != null && MediaType.TEXT_EVENT_STREAM.isCompatibleWith(contentType)) {
                exchange.getResponse().getHeaders().set("X-Accel-Buffering", "no");
                exchange.getResponse().getHeaders().setCacheControl("no-cache");
            }
            return Mono.empty();
        });
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return -50;
    }
}

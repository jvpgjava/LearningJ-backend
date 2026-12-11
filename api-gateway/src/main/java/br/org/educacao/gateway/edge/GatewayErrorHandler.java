package br.org.educacao.gateway.edge;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import org.springframework.boot.webflux.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Problem Details (RFC 9457) para todos os erros do gateway, sem stack
 * trace, SQL ou detalhe interno. 404 de rota desconhecida vira
 * route_not_found; timeout de upstream vira 504.
 */
@Component
@Order(-2)
public class GatewayErrorHandler implements ErrorWebExceptionHandler {

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }
        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        String code = "internal_error";
        String title = "Erro interno";
        Throwable cause = ex;
        if (ex instanceof ResponseStatusException rse) {
            status = HttpStatus.resolve(rse.getStatusCode().value());
            if (status == null) {
                status = HttpStatus.INTERNAL_SERVER_ERROR;
            }
            if (status == HttpStatus.NOT_FOUND) {
                code = "route_not_found";
                title = "Rota não encontrada";
            } else {
                code = "http_" + status.value();
                title = status.getReasonPhrase();
            }
            cause = rse.getCause() != null ? rse.getCause() : ex;
        } else if (cause instanceof java.util.concurrent.TimeoutException
                || (cause.getCause() instanceof java.util.concurrent.TimeoutException)) {
            status = HttpStatus.GATEWAY_TIMEOUT;
            code = "upstream_timeout";
            title = "Tempo esgotado no serviço";
        }
        String traceId = (String) exchange.getAttribute(RequestIdWebFilter.REQUEST_ID_ATTRIBUTE);
        if (traceId == null) {
            traceId = UUID.randomUUID().toString();
        }
        String body = "{\"type\":\"about:blank\",\"title\":\"" + title + "\","
                + "\"status\":" + status.value() + ",\"detail\":\"" + title + "\","
                + "\"code\":\"" + code + "\",\"traceId\":\"" + traceId + "\"}";
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        return exchange.getResponse().writeWith(
                Mono.just(exchange.getResponse().bufferFactory().wrap(bytes)));
    }
}

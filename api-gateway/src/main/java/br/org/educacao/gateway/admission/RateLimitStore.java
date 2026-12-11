package br.org.educacao.gateway.admission;

import java.time.Duration;
import reactor.core.publisher.Mono;

public interface RateLimitStore {

    Mono<Boolean> tryConsume(String key, int limit, Duration window);
}

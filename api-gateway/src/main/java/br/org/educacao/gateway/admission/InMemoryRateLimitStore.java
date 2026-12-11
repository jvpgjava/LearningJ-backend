package br.org.educacao.gateway.admission;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Janela fixa em memória (instância única). Usado em testes e quando o
 * Redis está desabilitado; em produção com réplicas, o limite distribuído
 * é o RedisRateLimitStore.
 */
@Component
@ConditionalOnProperty(name = "learningj.rate-limit.store", havingValue = "in-memory")
public class InMemoryRateLimitStore implements RateLimitStore {

    private record Window(AtomicLong count, long windowStartMillis) {
    }

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    @Override
    public Mono<Boolean> tryConsume(String key, int limit, Duration window) {
        long now = System.currentTimeMillis();
        long windowMillis = window.toMillis();
        Window result = windows.compute(key, (k, current) -> {
            if (current == null || now - current.windowStartMillis() >= windowMillis) {
                return new Window(new AtomicLong(1), now);
            }
            current.count().incrementAndGet();
            return current;
        });
        return Mono.just(result.count().get() <= limit);
    }
}

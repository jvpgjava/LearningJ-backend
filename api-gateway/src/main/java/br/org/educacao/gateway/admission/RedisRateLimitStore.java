package br.org.educacao.gateway.admission;

import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Janela fixa distribuída no Redis (INCR + PEXPIRE atômicos via Lua):
 * duas réplicas compartilham o mesmo limite. Erro de Redis propaga para
 * o filtro decidir fail-closed/fail-open conforme a rota.
 */
@Component
@ConditionalOnProperty(name = "learningj.rate-limit.store", havingValue = "redis", matchIfMissing = true)
public class RedisRateLimitStore implements RateLimitStore {

    private static final RedisScript<Long> SCRIPT = RedisScript.of(
            "local c = redis.call('INCR', KEYS[1]); "
                    + "if c == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]) end; return c;",
            Long.class);

    private final ReactiveStringRedisTemplate redis;

    public RedisRateLimitStore(ReactiveStringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public Mono<Boolean> tryConsume(String key, int limit, Duration window) {
        return redis.execute(SCRIPT, java.util.List.of(key),
                        java.util.List.of(String.valueOf(window.toMillis())))
                .next()
                .map(count -> count <= limit);
    }
}

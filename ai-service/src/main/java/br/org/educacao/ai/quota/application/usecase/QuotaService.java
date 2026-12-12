package br.org.educacao.ai.quota.application.usecase;

import br.org.educacao.ai.quota.application.port.out.AiStore;
import br.org.educacao.ai.quota.domain.model.QuotaPolicy;
import br.org.educacao.ai.shared.application.port.out.AuthorizationPort;
import br.org.educacao.ai.shared.domain.exception.ForbiddenException;
import br.org.educacao.ai.shared.domain.exception.QueueFullException;
import br.org.educacao.ai.quota.application.port.out.AiStore.UsageTotals;
import br.org.educacao.ai.shared.domain.exception.QuotaExceededException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Fair-use por usuário: orçamento diário de tokens/requisições (ledger) e
 * concorrência limitada. 429 para orçamento, 503 para fila/concorrência.
 */
@Service
public class QuotaService {

    private final AiStore store;
    private final AuthorizationPort authorization;
    private final QuotaPolicy defaults;
    private final ConcurrentHashMap<UUID, AtomicInteger> active = new ConcurrentHashMap<>();

    @Autowired
    public QuotaService(AiStore store, AuthorizationPort authorization,
                        @Value("${ai.quota.daily-token-budget:50000}") long dailyTokenBudget,
                        @Value("${ai.quota.daily-request-budget:100}") long dailyRequestBudget,
                        @Value("${ai.quota.max-concurrent-per-user:2}") int maxConcurrent,
                        @Value("${ai.quota.max-output-tokens:1024}") int maxOutputTokens) {
        this.store = store;
        this.authorization = authorization;
        this.defaults = new QuotaPolicy(dailyTokenBudget, dailyRequestBudget, maxConcurrent,
                maxOutputTokens, Instant.EPOCH, null);
    }

    public QuotaPolicy policy() {
        return store.findPolicy().orElse(defaults);
    }

    public QuotaPolicy updatePolicy(UUID actorId, long dailyTokenBudget,
                                    long dailyRequestBudget, int maxConcurrentPerUser,
                                    int maxOutputTokens) {
        if (!authorization.isAllowed(actorId, "ai:manage", "GLOBAL", null)) {
            throw new ForbiddenException("sem permissão para gerenciar políticas de IA");
        }
        QuotaPolicy policy = new QuotaPolicy(dailyTokenBudget, dailyRequestBudget,
                maxConcurrentPerUser, maxOutputTokens, Instant.now(), actorId);
        store.savePolicy(policy);
        return policy;
    }

    public QuotaPolicy requirePolicyAdmin(UUID actorId) {
        if (!authorization.isAllowed(actorId, "ai:manage", "GLOBAL", null)) {
            throw new ForbiddenException("sem permissão para gerenciar políticas de IA");
        }
        return policy();
    }

    /** Checagem síncrona para responder 429/503 antes de abrir o stream. */
    public void checkAvailable(UUID userId, long estimatedTokens) {
        QuotaPolicy policy = policy();
        UsageTotals usage = store.usageSince(userId, periodStart());
        if (usage.requests() + 1 > policy.dailyRequestBudget()
                || usage.totalTokens() + estimatedTokens > policy.dailyTokenBudget()) {
            throw new QuotaExceededException("orçamento diário de IA excedido");
        }
        AtomicInteger counter = active.get(userId);
        if (counter != null && counter.get() >= policy.maxConcurrentPerUser()) {
            throw new QueueFullException("muitas respostas de IA em andamento");
        }
    }

    public Reservation reserve(UUID userId, long estimatedTokens) {
        QuotaPolicy policy = policy();
        UsageTotals usage = store.usageSince(userId, periodStart());
        if (usage.requests() + 1 > policy.dailyRequestBudget()
                || usage.totalTokens() + estimatedTokens > policy.dailyTokenBudget()) {
            throw new QuotaExceededException("orçamento diário de IA excedido");
        }
        AtomicInteger counter = active.computeIfAbsent(userId, id -> new AtomicInteger());
        synchronized (counter) {
            if (counter.get() >= policy.maxConcurrentPerUser()) {
                throw new QueueFullException("muitas respostas de IA em andamento");
            }
            counter.incrementAndGet();
        }
        return new Reservation(userId, policy);
    }

    public UsageTotals usageToday(UUID userId) {
        return store.usageSince(userId, periodStart());
    }

    public static Instant periodStart() {
        return LocalDate.now(ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    public static Instant periodEnd() {
        return periodStart().plusSeconds(86400);
    }

    public final class Reservation implements AutoCloseable {

        private final UUID userId;
        private final QuotaPolicy policy;
        private boolean closed;

        private Reservation(UUID userId, QuotaPolicy policy) {
            this.userId = userId;
            this.policy = policy;
        }

        public QuotaPolicy policy() {
            return policy;
        }

        @Override
        public void close() {
            if (!closed) {
                closed = true;
                AtomicInteger counter = active.get(userId);
                if (counter != null) {
                    counter.decrementAndGet();
                }
            }
        }
    }
}

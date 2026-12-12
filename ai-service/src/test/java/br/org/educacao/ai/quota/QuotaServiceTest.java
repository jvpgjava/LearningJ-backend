package br.org.educacao.ai.quota;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.org.educacao.ai.quota.application.usecase.QuotaService;
import br.org.educacao.ai.shared.domain.exception.ForbiddenException;
import br.org.educacao.ai.tutor.FakeAiStore;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class QuotaServiceTest {

    @Test
    void politicaAdminExigeAiManage() {
        FakeAiStore store = new FakeAiStore();
        UUID admin = UUID.randomUUID();
        QuotaService quotas = new QuotaService(store,
                (userId, action, scopeType, scopeId) -> userId.equals(admin)
                        && "ai:manage".equals(action) && "GLOBAL".equals(scopeType),
                50000, 100, 2, 1024);
        assertThrows(ForbiddenException.class,
                () -> quotas.requirePolicyAdmin(UUID.randomUUID()));
        assertThrows(ForbiddenException.class,
                () -> quotas.updatePolicy(UUID.randomUUID(), 1, 1, 1, 64));
        var updated = quotas.updatePolicy(admin, 60000, 120, 3, 2048);
        assertEquals(60000, updated.dailyTokenBudget());
        assertEquals(admin, quotas.requirePolicyAdmin(admin).updatedBy());
        assertEquals(120, quotas.policy().dailyRequestBudget());
    }

    @Test
    void politicaInvalidaEhRejeitada() {
        QuotaService quotas = new QuotaService(new FakeAiStore(),
                (u, a, s, id) -> true, 50000, 100, 2, 1024);
        assertThrows(IllegalArgumentException.class,
                () -> quotas.updatePolicy(UUID.randomUUID(), 0, 100, 2, 1024));
    }
}

package br.org.educacao.identity.access.domain.service;

import br.org.educacao.identity.access.domain.model.AccessDecision;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.Role;
import br.org.educacao.identity.access.domain.model.ScopeType;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Decisão autoritativa de acesso. Nega por padrão: só concede quando existe
 * uma concessão ativa, não revogada, dentro da janela de validade, cuja role
 * contém a ação e cujo escopo cobre o escopo pedido.
 */
public final class AccessDecider {

    private AccessDecider() {
    }

    public static AccessDecision decide(List<Grant> grants, Map<String, Role> rolesByCode,
                                        String action, ScopeType scopeType, UUID scopeId,
                                        long revision, Instant now) {
        Instant earliestExpiry = null;
        for (Grant grant : grants) {
            if (!grant.isActiveAt(now)) {
                continue;
            }
            if (!grant.covers(scopeType, scopeId)) {
                continue;
            }
            Role role = rolesByCode.get(grant.roleCode());
            if (role == null || !role.grants(action)) {
                continue;
            }
            if (grant.expiresAt() != null
                    && (earliestExpiry == null || grant.expiresAt().isBefore(earliestExpiry))) {
                earliestExpiry = grant.expiresAt();
            }
            return AccessDecision.allow("grant:" + grant.id(), revision, earliestExpiry);
        }
        return AccessDecision.deny("no_active_grant", revision);
    }
}

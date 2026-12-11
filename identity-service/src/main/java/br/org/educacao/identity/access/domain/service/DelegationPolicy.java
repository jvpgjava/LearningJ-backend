package br.org.educacao.identity.access.domain.service;

import br.org.educacao.identity.access.domain.model.Role;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/**
 * Hierarquia de delegação: ninguém atribui papel acima do seu próprio nível
 * nem permissões que não possui no escopo. Autoatribuição é proibida.
 */
public final class DelegationPolicy {

    private DelegationPolicy() {
    }

    public static boolean canAssign(Collection<Role> grantorRoles,
                                    Set<String> grantorPermissionsInScope,
                                    Role targetRole,
                                    UUID grantorId, UUID targetUserId) {
        if (grantorId.equals(targetUserId)) {
            return false;
        }
        if (!grantorPermissionsInScope.contains("role:assign")) {
            return false;
        }
        int maxRank = grantorRoles.stream().mapToInt(Role::rank).max().orElse(0);
        if (targetRole.rank() > maxRank) {
            return false;
        }
        return grantorPermissionsInScope.containsAll(targetRole.permissions());
    }
}

package br.org.educacao.identity.access.application.usecase;

import br.org.educacao.identity.access.application.port.in.EffectivePermissionsUseCase;
import br.org.educacao.identity.access.application.port.out.GrantRepository;
import br.org.educacao.identity.access.application.port.out.RoleRepository;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.Role;
import br.org.educacao.identity.access.domain.model.ScopeType;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EffectivePermissionsService implements EffectivePermissionsUseCase {

    private final GrantRepository grants;
    private final RoleRepository roles;
    private final Clock clock;

    public EffectivePermissionsService(GrantRepository grants, RoleRepository roles, Clock clock) {
        this.grants = grants;
        this.roles = roles;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public EffectivePermissions permissionsFor(UUID userId) {
        Map<String, Role> rolesByCode = roles.findAll().stream()
                .collect(Collectors.toMap(Role::code, Function.identity()));
        Set<String> global = new HashSet<>();
        List<ScopedPermissions> scoped = new ArrayList<>();
        for (Grant grant : grants.findByUserId(userId)) {
            if (!grant.isActiveAt(clock.instant())) {
                continue;
            }
            Role role = rolesByCode.get(grant.roleCode());
            if (role == null) {
                continue;
            }
            if (grant.scopeType() == ScopeType.GLOBAL) {
                global.addAll(role.permissions());
            } else {
                scoped.add(new ScopedPermissions(grant.scopeType().name(),
                        grant.scopeId(), role.permissions()));
            }
        }
        return new EffectivePermissions(Set.copyOf(global), List.copyOf(scoped));
    }
}

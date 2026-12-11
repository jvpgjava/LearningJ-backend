package br.org.educacao.identity.access.application.usecase;

import br.org.educacao.identity.access.application.port.in.AccessCheckUseCase;
import br.org.educacao.identity.access.application.port.out.GrantRepository;
import br.org.educacao.identity.access.application.port.out.RoleRepository;
import br.org.educacao.identity.access.domain.model.AccessDecision;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.Role;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.access.domain.service.AccessDecider;
import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccessCheckService implements AccessCheckUseCase {

    private final GrantRepository grants;
    private final RoleRepository roles;
    private final UserProfileRepository profiles;
    private final Clock clock;

    public AccessCheckService(GrantRepository grants, RoleRepository roles,
                              UserProfileRepository profiles, Clock clock) {
        this.grants = grants;
        this.roles = roles;
        this.profiles = profiles;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public AccessDecision check(UUID userId, String action, ScopeType scopeType, UUID scopeId) {
        UserProfile profile = profiles.findById(userId).orElse(null);
        if (profile == null) {
            return AccessDecision.deny("unknown_subject", 0);
        }
        if (profile.isSuspended()) {
            return AccessDecision.deny("account_suspended", 0);
        }
        if (profile.isDeleted()) {
            return AccessDecision.deny("account_deleted", 0);
        }
        List<Grant> userGrants = grants.findByUserId(userId);
        Map<String, Role> rolesByCode = roles.findAll().stream()
                .collect(Collectors.toMap(Role::code, Function.identity()));
        return AccessDecider.decide(userGrants, rolesByCode, action, scopeType, scopeId,
                profile.accessRevision(), clock.instant());
    }
}

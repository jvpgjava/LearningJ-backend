package br.org.educacao.identity.access.application.usecase;

import br.org.educacao.identity.access.application.port.in.GrantRoleUseCase;
import br.org.educacao.identity.access.application.port.in.SystemGrantUseCase;
import br.org.educacao.identity.access.application.port.out.GrantRepository;
import br.org.educacao.identity.access.application.port.out.RoleRepository;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.Role;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.access.domain.service.DelegationPolicy;
import br.org.educacao.identity.audit.domain.model.AuditEntry;
import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.application.port.out.AuditPort;
import br.org.educacao.identity.shared.application.port.out.OutboxPort;
import br.org.educacao.identity.shared.domain.exception.ForbiddenException;
import br.org.educacao.identity.shared.domain.exception.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GrantRoleService implements GrantRoleUseCase, SystemGrantUseCase {

    private final GrantRepository grants;
    private final RoleRepository roles;
    private final UserProfileRepository profiles;
    private final OutboxPort outbox;
    private final AuditPort audit;
    private final Clock clock;

    public GrantRoleService(GrantRepository grants, RoleRepository roles,
                            UserProfileRepository profiles, OutboxPort outbox,
                            AuditPort audit, Clock clock) {
        this.grants = grants;
        this.roles = roles;
        this.profiles = profiles;
        this.outbox = outbox;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Grant assign(UUID grantorId, UUID targetUserId, String roleCode,
                        ScopeType scopeType, UUID scopeId, Instant startsAt, Instant expiresAt) {
        Role targetRole = roles.findByCode(roleCode)
                .orElseThrow(() -> new NotFoundException("role não encontrada"));
        UserProfile target = profiles.findById(targetUserId)
                .orElseThrow(() -> new NotFoundException("usuário não encontrado"));
        if (target.isBlocked()) {
            throw new ForbiddenException("usuário bloqueado");
        }
        checkDelegation(grantorId, targetUserId, targetRole, scopeType, scopeId);
        return doAssign(grantorId, target, roleCode, scopeType, scopeId, startsAt, expiresAt);
    }

    @Override
    @Transactional
    public Grant grant(UUID actorId, UUID targetUserId, String roleCode,
                       ScopeType scopeType, UUID scopeId, Instant startsAt, Instant expiresAt) {
        roles.findByCode(roleCode)
                .orElseThrow(() -> new NotFoundException("role não encontrada"));
        UserProfile target = profiles.findById(targetUserId)
                .orElseThrow(() -> new NotFoundException("usuário não encontrado"));
        if (target.isBlocked()) {
            throw new ForbiddenException("usuário bloqueado");
        }
        return doAssign(actorId, target, roleCode, scopeType, scopeId, startsAt, expiresAt);
    }

    private Grant doAssign(UUID grantorId, UserProfile target, String roleCode,
                           ScopeType scopeType, UUID scopeId, Instant startsAt, Instant expiresAt) {
        Instant start = startsAt != null ? startsAt : clock.instant();
        Grant grant = new Grant(UUID.randomUUID(), target.id(), roleCode, scopeType,
                scopeId, start, expiresAt, null, grantorId);
        try {
            grant = grants.save(grant);
        } catch (DataIntegrityViolationException e) {
            // concessão ativa idêntica já existe: não duplica
            grant = grants.findActive(target.id(), roleCode, scopeType, scopeId)
                    .orElseThrow(() -> e);
            return grant;
        }
        profiles.incrementAccessRevision(target.id());
        audit.record(new AuditEntry(
                UUID.randomUUID(), grantorId, "grant.assign", "grant", grant.id(),
                "role=" + roleCode + " scope=" + scopeType, clock.instant()));
        outbox.publish("identity.access.changed.v1", target.id(), "user_profile",
                Map.of("subjectId", target.id().toString(),
                        "scopeType", scopeType.name(),
                        "scopeId", scopeId == null ? "" : scopeId.toString(),
                        "revision", String.valueOf(target.accessRevision() + 1)),
                null);
        return grant;
    }

    private void checkDelegation(UUID grantorId, UUID targetUserId, Role targetRole,
                                 ScopeType scopeType, UUID scopeId) {
        List<Grant> grantorGrants = grants.findByUserId(grantorId);
        Map<String, Role> rolesByCode = roles.findAll().stream()
                .collect(Collectors.toMap(Role::code, r -> r));
        Instant now = clock.instant();
        Set<String> grantorPermissions = grantorGrants.stream()
                .filter(g -> g.isActiveAt(now) && g.covers(scopeType, scopeId))
                .map(Grant::roleCode)
                .map(rolesByCode::get)
                .filter(r -> r != null)
                .flatMap(r -> r.permissions().stream())
                .collect(Collectors.toSet());
        List<Role> grantorRoles = grantorGrants.stream()
                .filter(g -> g.isActiveAt(now))
                .map(Grant::roleCode)
                .map(rolesByCode::get)
                .filter(r -> r != null)
                .toList();
        if (!DelegationPolicy.canAssign(grantorRoles, grantorPermissions, targetRole,
                grantorId, targetUserId)) {
            throw new ForbiddenException("delegação não permitida");
        }
    }
}

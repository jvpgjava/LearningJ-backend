package br.org.educacao.identity.audit.application.usecase;

import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.access.application.port.out.GrantRepository;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.audit.application.port.in.PrivacyUseCase;
import br.org.educacao.identity.audit.application.port.out.AuditRepository;
import br.org.educacao.identity.audit.domain.model.AuditEntry;
import br.org.educacao.identity.creator.application.port.out.CreatorApplicationRepository;
import br.org.educacao.identity.organization.application.port.out.MembershipRepository;
import br.org.educacao.identity.organization.domain.model.Membership;
import br.org.educacao.identity.organization.domain.model.MembershipStatus;
import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.application.port.out.PageResult;
import br.org.educacao.identity.shared.domain.exception.NotFoundException;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PrivacyService implements PrivacyUseCase {

    private final UserProfileRepository profiles;
    private final GrantRepository grants;
    private final MembershipRepository memberships;
    private final CreatorApplicationRepository applications;
    private final AuditRepository auditRepository;
    private final AuthorizationService authorization;
    private final Clock clock;

    public PrivacyService(UserProfileRepository profiles, GrantRepository grants,
                          MembershipRepository memberships,
                          CreatorApplicationRepository applications,
                          AuditRepository auditRepository,
                          AuthorizationService authorization, Clock clock) {
        this.profiles = profiles;
        this.grants = grants;
        this.memberships = memberships;
        this.applications = applications;
        this.auditRepository = auditRepository;
        this.authorization = authorization;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public UserExport exportData(UUID userId) {
        UserProfile profile = profiles.findById(userId)
                .orElseThrow(() -> new NotFoundException("perfil não encontrado"));
        PageResult<AuditEntry> trail = auditRepository.findPage(userId, null, 0, 100);
        return new UserExport(profile, grants.findByUserId(userId),
                memberships.findByUserId(userId), applications.findByUserId(userId),
                trail.items());
    }

    @Override
    @Transactional
    public void erase(UUID adminId, UUID userId) {
        authorization.require(adminId, "user:manage", "GLOBAL", null);
        doErase(userId);
        auditRepository.save(new AuditEntry(UUID.randomUUID(), adminId, "user.erase",
                "user_profile", userId, "exclusão de dados (LGPD)", clock.instant()));
    }

    @Override
    @Transactional
    public void eraseSelf(UUID userId) {
        doErase(userId);
        auditRepository.save(new AuditEntry(UUID.randomUUID(), userId, "user.erase_self",
                "user_profile", userId, "autoexclusão de dados (LGPD)", clock.instant()));
    }

    private void doErase(UUID userId) {
        UserProfile profile = profiles.findById(userId)
                .orElseThrow(() -> new NotFoundException("perfil não encontrado"));
        for (Grant grant : grants.findByUserId(userId)) {
            if (!grant.isRevoked()) {
                grants.save(grant.revoke(clock.instant()));
            }
        }
        for (Membership membership : memberships.findByUserId(userId)) {
            if (membership.status() == MembershipStatus.ACTIVE) {
                memberships.save(membership.remove());
            }
        }
        profiles.save(profile.erase());
        profiles.incrementAccessRevision(userId);
    }

    @Override
    @Transactional
    public UserProfile suspend(UUID adminId, UUID userId) {
        authorization.require(adminId, "user:manage", "GLOBAL", null);
        UserProfile profile = profiles.findById(userId)
                .orElseThrow(() -> new NotFoundException("perfil não encontrado"));
        UserProfile suspended = profiles.save(profile.suspend());
        auditRepository.save(new AuditEntry(UUID.randomUUID(), adminId, "user.suspend",
                "user_profile", userId, "conta suspensa", clock.instant()));
        return suspended;
    }

    @Override
    @Transactional
    public UserProfile reactivate(UUID adminId, UUID userId) {
        authorization.require(adminId, "user:manage", "GLOBAL", null);
        UserProfile profile = profiles.findById(userId)
                .orElseThrow(() -> new NotFoundException("perfil não encontrado"));
        UserProfile active = profiles.save(profile.reactivate());
        auditRepository.save(new AuditEntry(UUID.randomUUID(), adminId, "user.reactivate",
                "user_profile", userId, "conta reativada", clock.instant()));
        return active;
    }
}

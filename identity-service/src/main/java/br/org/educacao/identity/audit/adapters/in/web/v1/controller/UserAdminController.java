package br.org.educacao.identity.audit.adapters.in.web.v1.controller;

import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.audit.application.port.in.PrivacyUseCase;
import br.org.educacao.identity.audit.application.port.out.AuditRepository;
import br.org.educacao.identity.audit.domain.model.AuditEntry;
import br.org.educacao.identity.profile.adapters.in.web.v1.dto.response.ProfileResponse;
import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.adapters.in.web.CurrentActor;
import br.org.educacao.identity.shared.application.port.out.PageResult;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class UserAdminController {

    private final AuthorizationService authorization;
    private final UserProfileRepository profiles;
    private final AuditRepository auditRepository;
    private final PrivacyUseCase privacy;

    public UserAdminController(AuthorizationService authorization, UserProfileRepository profiles,
                               AuditRepository auditRepository, PrivacyUseCase privacy) {
        this.authorization = authorization;
        this.profiles = profiles;
        this.auditRepository = auditRepository;
        this.privacy = privacy;
    }

    @GetMapping("/users")
    public PageResult<ProfileResponse> listUsers(HttpServletRequest request,
                                                 @RequestParam(required = false) String status,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size,
                                                 @RequestParam(defaultValue = "createdAt,desc") String sort) {
        UserProfile actor = CurrentActor.requireProfile(request);
        authorization.require(actor.id(), "user:manage", "GLOBAL", null);
        if (status != null && !status.isBlank()) {
            ProfileStatus.valueOf(status);
        }
        PageResult<UserProfile> result = profiles.findPage(status, page, size, sort);
        return new PageResult<>(result.items().stream().map(ProfileResponse::from).toList(),
                result.total(), result.page(), result.size());
    }

    @PostMapping("/users/{id}/suspend")
    public ProfileResponse suspend(HttpServletRequest request, @PathVariable UUID id) {
        UserProfile actor = CurrentActor.requireProfile(request);
        return ProfileResponse.from(privacy.suspend(actor.id(), id));
    }

    @PostMapping("/users/{id}/unsuspend")
    public ProfileResponse unsuspend(HttpServletRequest request, @PathVariable UUID id) {
        UserProfile actor = CurrentActor.requireProfile(request);
        return ProfileResponse.from(privacy.reactivate(actor.id(), id));
    }

    @PostMapping("/users/{id}/erase")
    public ResponseEntity<Void> erase(HttpServletRequest request, @PathVariable UUID id) {
        UserProfile actor = CurrentActor.requireProfile(request);
        privacy.erase(actor.id(), id);
        return ResponseEntity.accepted().build();
    }

    @GetMapping("/audit")
    public PageResult<AuditResponse> listAudit(HttpServletRequest request,
                                               @RequestParam(required = false) UUID actorId,
                                               @RequestParam(required = false) String action,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        UserProfile actor = CurrentActor.requireProfile(request);
        authorization.require(actor.id(), "audit:read", "GLOBAL", null);
        PageResult<AuditEntry> result = auditRepository.findPage(actorId, action, page, size);
        return new PageResult<>(result.items().stream().map(AuditResponse::from).toList(),
                result.total(), result.page(), result.size());
    }

    public record AuditResponse(UUID id, UUID actorId, String action, String targetType,
                                UUID targetId, String detail, Instant occurredAt) {
        static AuditResponse from(AuditEntry entry) {
            return new AuditResponse(entry.id(), entry.actorId(), entry.action(),
                    entry.targetType(), entry.targetId(), entry.detail(), entry.occurredAt());
        }
    }
}

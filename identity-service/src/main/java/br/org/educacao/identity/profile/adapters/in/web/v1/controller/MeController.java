package br.org.educacao.identity.profile.adapters.in.web.v1.controller;

import br.org.educacao.identity.access.application.port.in.EffectivePermissionsUseCase;
import br.org.educacao.identity.audit.application.port.in.PrivacyUseCase;
import br.org.educacao.identity.profile.adapters.in.web.v1.dto.request.UpdateProfileRequest;
import br.org.educacao.identity.profile.adapters.in.web.v1.dto.response.PermissionsResponse;
import br.org.educacao.identity.profile.adapters.in.web.v1.dto.response.ProfileResponse;
import br.org.educacao.identity.profile.adapters.in.web.v1.dto.response.UserExportResponse;
import br.org.educacao.identity.profile.application.port.in.UpdateProfileUseCase;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.adapters.in.web.CurrentActor;
import br.org.educacao.identity.shared.application.port.out.RevokedTokenRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
public class MeController {

    private final UpdateProfileUseCase updateProfile;
    private final EffectivePermissionsUseCase effectivePermissions;
    private final PrivacyUseCase privacy;
    private final RevokedTokenRepository revokedTokens;

    public MeController(UpdateProfileUseCase updateProfile,
                        EffectivePermissionsUseCase effectivePermissions,
                        PrivacyUseCase privacy, RevokedTokenRepository revokedTokens) {
        this.updateProfile = updateProfile;
        this.effectivePermissions = effectivePermissions;
        this.privacy = privacy;
        this.revokedTokens = revokedTokens;
    }

    @GetMapping
    public ProfileResponse me(HttpServletRequest request) {
        return ProfileResponse.from(CurrentActor.requireProfile(request));
    }

    @PatchMapping
    public ProfileResponse update(HttpServletRequest request,
                                  @Valid @RequestBody UpdateProfileRequest body) {
        UserProfile profile = CurrentActor.requireProfile(request);
        return ProfileResponse.from(updateProfile.update(profile.id(), body.displayName()));
    }

    @GetMapping("/permissions")
    public PermissionsResponse permissions(HttpServletRequest request) {
        UserProfile profile = CurrentActor.requireProfile(request);
        return PermissionsResponse.from(effectivePermissions.permissionsFor(profile.id()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            var jwt = jwtAuth.getToken();
            String jti = jwt.getId();
            if (jti == null || jti.isBlank()) {
                return ResponseEntity.badRequest().build();
            }
            Instant expiresAt = jwt.getExpiresAt() != null
                    ? jwt.getExpiresAt() : Instant.now().plusSeconds(3600);
            revokedTokens.revoke(jti, jwt.getSubject(), expiresAt);
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    @GetMapping("/export")
    public UserExportResponse exportData(HttpServletRequest request) {
        UserProfile profile = CurrentActor.requireProfile(request);
        return UserExportResponse.from(privacy.exportData(profile.id()));
    }

    @PostMapping("/delete")
    public ResponseEntity<Void> delete(HttpServletRequest request) {
        UserProfile profile = CurrentActor.requireProfile(request);
        privacy.eraseSelf(profile.id());
        return ResponseEntity.accepted().build();
    }
}

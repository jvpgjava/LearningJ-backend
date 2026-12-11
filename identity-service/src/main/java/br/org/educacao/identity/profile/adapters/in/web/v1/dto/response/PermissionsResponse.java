package br.org.educacao.identity.profile.adapters.in.web.v1.dto.response;

import br.org.educacao.identity.access.application.port.in.EffectivePermissionsUseCase.EffectivePermissions;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record PermissionsResponse(Set<String> global, List<ScopedPermissionsResponse> scoped) {

    public record ScopedPermissionsResponse(String scopeType, UUID scopeId, Set<String> permissions) {
    }

    public static PermissionsResponse from(EffectivePermissions permissions) {
        return new PermissionsResponse(permissions.global(),
                permissions.scoped().stream()
                        .map(s -> new ScopedPermissionsResponse(s.scopeType(), s.scopeId(), s.permissions()))
                        .toList());
    }
}

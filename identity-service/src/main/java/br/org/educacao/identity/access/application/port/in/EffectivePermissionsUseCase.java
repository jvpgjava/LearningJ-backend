package br.org.educacao.identity.access.application.port.in;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface EffectivePermissionsUseCase {

    EffectivePermissions permissionsFor(UUID userId);

    record ScopedPermissions(String scopeType, UUID scopeId, Set<String> permissions) {
    }

    record EffectivePermissions(Set<String> global, List<ScopedPermissions> scoped) {
    }
}

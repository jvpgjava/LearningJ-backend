package br.org.educacao.identity.organization.domain.model;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record Membership(UUID id, UUID organizationId, UUID userId, String role, MembershipStatus status) {

    public static final Set<String> ORG_ROLES = Set.of("ORGANIZATION_ADMIN", "MEMBER");

    public Membership {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(organizationId, "organizationId");
        Objects.requireNonNull(userId, "userId");
        if (!ORG_ROLES.contains(role)) {
            throw new IllegalArgumentException("role de membership inválido");
        }
        Objects.requireNonNull(status, "status");
    }

    public Membership remove() {
        return new Membership(id, organizationId, userId, role, MembershipStatus.REMOVED);
    }
}

package br.org.educacao.identity.access.domain.model;

import java.util.Set;

public final class PermissionCatalog {

    public static final Set<String> ALL = Set.of(
            "course:create",
            "course:edit",
            "course:publish",
            "material:upload",
            "assessment:manage",
            "research:publish",
            "theme:publish",
            "theme:manage",
            "role:assign",
            "creator:review",
            "organization:create",
            "organization:manage",
            "invitation:manage",
            "user:manage",
            "audit:read",
            "content:moderate",
            "ai:manage");

    private PermissionCatalog() {
    }

    public static boolean isKnown(String code) {
        return code != null && ALL.contains(code);
    }

    public static void requireKnown(String code) {
        if (!isKnown(code)) {
            throw new IllegalArgumentException("permissão desconhecida: " + code);
        }
    }

    public static void requireKnownAll(Iterable<String> codes) {
        for (String code : codes) {
            requireKnown(code);
        }
    }
}

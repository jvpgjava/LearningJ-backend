package br.org.educacao.identity.access.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.application.port.out.GrantRepository;
import br.org.educacao.identity.access.application.port.out.RoleRepository;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.Role;
import br.org.educacao.identity.access.domain.model.ScopeType;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EffectivePermissionsServiceTest {

    @Mock
    GrantRepository grants;

    @Mock
    RoleRepository roles;

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private Grant grant(String roleCode, ScopeType scopeType, UUID scopeId, Instant expiresAt) {
        return new Grant(UUID.randomUUID(), UUID.randomUUID(), roleCode, scopeType, scopeId,
                NOW.minusSeconds(60), expiresAt, null, UUID.randomUUID());
    }

    @Test
    void permissionsForAgregaGlobaisEEscopadas() {
        UUID userId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        when(roles.findAll()).thenReturn(List.of(
                new Role("TEACHER", "Professor", 30, Set.of("course:create", "course:edit")),
                new Role("ADMIN", "Admin", 80, Set.of("role:assign"))));
        when(grants.findByUserId(userId)).thenReturn(List.of(
                grant("TEACHER", ScopeType.GLOBAL, null, null),
                grant("TEACHER", ScopeType.COURSE, courseId, null)));

        var result = new EffectivePermissionsService(grants, roles, CLOCK).permissionsFor(userId);

        assertEquals(Set.of("course:create", "course:edit"), result.global());
        assertEquals(1, result.scoped().size());
        assertEquals("COURSE", result.scoped().get(0).scopeType());
        assertEquals(courseId, result.scoped().get(0).scopeId());
    }

    @Test
    void permissionsForIgnoraExpiradosEDesconhecidos() {
        UUID userId = UUID.randomUUID();
        when(roles.findAll()).thenReturn(List.of(
                new Role("TEACHER", "Professor", 30, Set.of("course:edit"))));
        when(grants.findByUserId(userId)).thenReturn(List.of(
                grant("TEACHER", ScopeType.GLOBAL, null, NOW.minusSeconds(10)),
                grant("DESCONHECIDA", ScopeType.GLOBAL, null, null)));

        var result = new EffectivePermissionsService(grants, roles, CLOCK).permissionsFor(userId);

        assertTrue(result.global().isEmpty());
        assertTrue(result.scoped().isEmpty());
    }

    @Test
    void permissionsForSemGrantsRetornaVazio() {
        UUID userId = UUID.randomUUID();
        when(roles.findAll()).thenReturn(List.of());
        when(grants.findByUserId(userId)).thenReturn(List.of());

        var result = new EffectivePermissionsService(grants, roles, CLOCK).permissionsFor(userId);

        assertTrue(result.global().isEmpty());
        assertTrue(result.scoped().isEmpty());
    }
}

package br.org.educacao.identity.access.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.identity.access.domain.model.AccessDecision;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.Role;
import br.org.educacao.identity.access.domain.model.ScopeType;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccessDeciderTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final UUID COURSE_A = UUID.randomUUID();
    private static final UUID COURSE_B = UUID.randomUUID();

    private static final Map<String, Role> ROLES = Map.of(
            "TEACHER", new Role("TEACHER", "Professor", 30,
                    Set.of("course:edit", "material:upload")),
            "STUDENT", new Role("STUDENT", "Estudante", 10, Set.of()));

    private Grant grant(String role, ScopeType scopeType, UUID scopeId, Instant startsAt,
                        Instant expiresAt, Instant revokedAt) {
        return new Grant(UUID.randomUUID(), UUID.randomUUID(), role, scopeType, scopeId,
                startsAt, expiresAt, revokedAt, UUID.randomUUID());
    }

    @Test
    void semGrantNegaPorPadrao() {
        AccessDecision decision = AccessDecider.decide(List.of(), ROLES,
                "course:edit", ScopeType.COURSE, COURSE_A, 3, NOW);
        assertFalse(decision.allowed());
        assertEquals("no_active_grant", decision.reason());
        assertEquals(3, decision.revision());
    }

    @Test
    void grantNoEscopoConcede() {
        Grant grant = grant("TEACHER", ScopeType.COURSE, COURSE_A,
                NOW.minusSeconds(60), null, null);
        AccessDecision decision = AccessDecider.decide(List.of(grant), ROLES,
                "course:edit", ScopeType.COURSE, COURSE_A, 1, NOW);
        assertTrue(decision.allowed());
    }

    @Test
    void professorDeUmCursoNaoAtuaEmOutro() {
        Grant grant = grant("TEACHER", ScopeType.COURSE, COURSE_A,
                NOW.minusSeconds(60), null, null);
        AccessDecision decision = AccessDecider.decide(List.of(grant), ROLES,
                "course:edit", ScopeType.COURSE, COURSE_B, 1, NOW);
        assertFalse(decision.allowed());
    }

    @Test
    void grantGlobalCobreQualquerEscopo() {
        Grant grant = grant("TEACHER", ScopeType.GLOBAL, null,
                NOW.minusSeconds(60), null, null);
        assertTrue(AccessDecider.decide(List.of(grant), ROLES,
                "material:upload", ScopeType.COURSE, COURSE_B, 1, NOW).allowed());
    }

    @Test
    void grantExpiradoNega() {
        Grant grant = grant("TEACHER", ScopeType.GLOBAL, null,
                NOW.minusSeconds(3600), NOW.minusSeconds(60), null);
        assertFalse(AccessDecider.decide(List.of(grant), ROLES,
                "course:edit", ScopeType.GLOBAL, null, 1, NOW).allowed());
    }

    @Test
    void grantRevogadoNega() {
        Grant grant = grant("TEACHER", ScopeType.GLOBAL, null,
                NOW.minusSeconds(3600), null, NOW.minusSeconds(60));
        assertFalse(AccessDecider.decide(List.of(grant), ROLES,
                "course:edit", ScopeType.GLOBAL, null, 1, NOW).allowed());
    }

    @Test
    void grantFuturoNega() {
        Grant grant = grant("TEACHER", ScopeType.GLOBAL, null,
                NOW.plusSeconds(3600), null, null);
        assertFalse(AccessDecider.decide(List.of(grant), ROLES,
                "course:edit", ScopeType.GLOBAL, null, 1, NOW).allowed());
    }

    @Test
    void acaoForaDaRoleNega() {
        Grant grant = grant("TEACHER", ScopeType.GLOBAL, null,
                NOW.minusSeconds(60), null, null);
        assertFalse(AccessDecider.decide(List.of(grant), ROLES,
                "course:publish", ScopeType.GLOBAL, null, 1, NOW).allowed());
    }
}

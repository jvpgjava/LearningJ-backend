package br.org.educacao.identity.access.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.application.port.out.GrantRepository;
import br.org.educacao.identity.access.application.port.out.RoleRepository;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.Role;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.application.port.out.AuditPort;
import br.org.educacao.identity.shared.application.port.out.OutboxPort;
import br.org.educacao.identity.shared.domain.exception.ForbiddenException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class GrantRoleServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final UUID ADMIN_ID = UUID.randomUUID();
    private static final UUID TARGET_ID = UUID.randomUUID();
    private static final UUID COURSE_A = UUID.randomUUID();
    private static final UUID COURSE_B = UUID.randomUUID();

    @Mock
    GrantRepository grants;

    @Mock
    RoleRepository roles;

    @Mock
    UserProfileRepository profiles;

    @Mock
    OutboxPort outbox;

    @Mock
    AuditPort audit;

    private static final Role ADMIN = new Role("ADMIN", "Admin", 80,
            Set.of("role:assign", "course:edit", "course:create", "material:upload",
                    "assessment:manage"));
    private static final Role TEACHER = new Role("TEACHER", "Professor", 30,
            Set.of("course:edit", "course:create", "material:upload"));

    private GrantRoleService service() {
        return new GrantRoleService(grants, roles, profiles, outbox, audit, CLOCK);
    }

    private void stubAdminGrants() {
        Grant adminGrant = new Grant(UUID.randomUUID(), ADMIN_ID, "ADMIN", ScopeType.GLOBAL,
                null, NOW.minusSeconds(60), null, null, ADMIN_ID);
        when(grants.findByUserId(ADMIN_ID)).thenReturn(List.of(adminGrant));
        when(roles.findAll()).thenReturn(List.of(ADMIN, TEACHER));
    }

    @Test
    void estudanteNaoSePromove() {
        Grant studentGrant = new Grant(UUID.randomUUID(), TARGET_ID, "STUDENT", ScopeType.GLOBAL,
                null, NOW.minusSeconds(60), null, null, TARGET_ID);
        when(roles.findByCode("TEACHER")).thenReturn(Optional.of(TEACHER));
        when(profiles.findById(TARGET_ID)).thenReturn(Optional.of(
                new UserProfile(TARGET_ID, "https://idp.test", "sub", "Aluno", ProfileStatus.ACTIVE)));
        when(grants.findByUserId(TARGET_ID)).thenReturn(List.of(studentGrant));
        when(roles.findAll()).thenReturn(List.of(TEACHER,
                new Role("STUDENT", "Estudante", 10, Set.of())));

        assertThrows(ForbiddenException.class, () -> service().assign(TARGET_ID, TARGET_ID,
                "TEACHER", ScopeType.GLOBAL, null, null, null));
    }

    @Test
    void adminAtribuiTeacherComEventoEAuditoria() {
        when(roles.findByCode("TEACHER")).thenReturn(Optional.of(TEACHER));
        when(profiles.findById(TARGET_ID)).thenReturn(Optional.of(
                new UserProfile(TARGET_ID, "https://idp.test", "sub", "Ana", ProfileStatus.ACTIVE)));
        stubAdminGrants();
        when(grants.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Grant grant = service().assign(ADMIN_ID, TARGET_ID, "TEACHER",
                ScopeType.COURSE, COURSE_A, null, null);

        assertTrue(grant.isActiveAt(NOW));
        verify(outbox).publish(any(), any(), any(), any(), any());
        verify(audit).record(any());
        verify(profiles).incrementAccessRevision(TARGET_ID);
    }

    @Test
    void professorANaoConcedeNoCursoB() {
        Grant teacherGrant = new Grant(UUID.randomUUID(), ADMIN_ID, "TEACHER", ScopeType.COURSE,
                COURSE_A, NOW.minusSeconds(60), null, null, ADMIN_ID);
        when(roles.findByCode("TEACHER")).thenReturn(Optional.of(TEACHER));
        when(profiles.findById(TARGET_ID)).thenReturn(Optional.of(
                new UserProfile(TARGET_ID, "https://idp.test", "sub", "Ana", ProfileStatus.ACTIVE)));
        when(grants.findByUserId(ADMIN_ID)).thenReturn(List.of(teacherGrant));
        when(roles.findAll()).thenReturn(List.of(ADMIN, TEACHER));

        assertThrows(ForbiddenException.class, () -> service().assign(ADMIN_ID, TARGET_ID,
                "TEACHER", ScopeType.COURSE, COURSE_B, null, null));
    }

    @Test
    void tentativaConcorrenteNaoDuplicaGrant() {
        when(roles.findByCode("TEACHER")).thenReturn(Optional.of(TEACHER));
        when(profiles.findById(TARGET_ID)).thenReturn(Optional.of(
                new UserProfile(TARGET_ID, "https://idp.test", "sub", "Ana", ProfileStatus.ACTIVE)));
        stubAdminGrants();
        Grant existing = new Grant(UUID.randomUUID(), TARGET_ID, "TEACHER", ScopeType.COURSE,
                COURSE_A, NOW.minusSeconds(60), null, null, ADMIN_ID);
        when(grants.save(any())).thenThrow(new DataIntegrityViolationException("dup"));
        when(grants.findActive(TARGET_ID, "TEACHER", ScopeType.COURSE, COURSE_A))
                .thenReturn(Optional.of(existing));

        Grant result = service().assign(ADMIN_ID, TARGET_ID, "TEACHER",
                ScopeType.COURSE, COURSE_A, null, null);
        assertEquals(existing, result);
        verify(outbox, org.mockito.Mockito.never()).publish(any(), any(), any(), any(), any());
    }
}

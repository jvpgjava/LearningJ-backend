package br.org.educacao.identity.access.domain.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.identity.access.domain.model.Role;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DelegationPolicyTest {

    private static final UUID ADMIN_ID = UUID.randomUUID();
    private static final UUID TARGET_ID = UUID.randomUUID();

    private static final Role ADMIN = new Role("ADMIN", "Admin", 80,
            Set.of("role:assign", "course:edit", "course:publish", "user:manage"));
    private static final Role TEACHER = new Role("TEACHER", "Professor", 30,
            Set.of("course:edit"));

    @Test
    void adminPodeAtribuirTeacher() {
        assertTrue(DelegationPolicy.canAssign(List.of(ADMIN),
                Set.of("role:assign", "course:edit"), TEACHER, ADMIN_ID, TARGET_ID));
    }

    @Test
    void autoatribuicaoNegada() {
        assertFalse(DelegationPolicy.canAssign(List.of(ADMIN),
                Set.of("role:assign", "course:edit"), TEACHER, ADMIN_ID, ADMIN_ID));
    }

    @Test
    void semRoleAssignNegada() {
        assertFalse(DelegationPolicy.canAssign(List.of(TEACHER),
                Set.of("course:edit"), TEACHER, ADMIN_ID, TARGET_ID));
    }

    @Test
    void papelAcimaDoProprioNivelNegado() {
        assertFalse(DelegationPolicy.canAssign(List.of(TEACHER),
                Set.of("role:assign", "course:edit"), ADMIN, ADMIN_ID, TARGET_ID));
    }

    @Test
    void permissaoQueNaoPossuiNegada() {
        assertFalse(DelegationPolicy.canAssign(List.of(ADMIN),
                Set.of("role:assign"), TEACHER, ADMIN_ID, TARGET_ID));
        assertFalse(DelegationPolicy.canAssign(List.of(ADMIN),
                Set.of("role:assign", "course:edit"),
                new Role("CONTENT_MANAGER", "Conteúdo", 50, Set.of("course:publish")),
                ADMIN_ID, TARGET_ID));
    }
}

package br.org.educacao.identity.organization.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class MembershipTest {

    @Test
    void membershipValidaERemove() {
        Membership m = new Membership(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "MEMBER", MembershipStatus.ACTIVE);

        Membership removed = m.remove();

        assertEquals(MembershipStatus.REMOVED, removed.status());
        assertEquals(m.id(), removed.id());
    }

    @Test
    void papelInvalidoLancaExcecao() {
        assertThrows(IllegalArgumentException.class, () -> new Membership(UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), "ADMIN", MembershipStatus.ACTIVE));
    }
}

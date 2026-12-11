package br.org.educacao.identity.organization.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrganizationTest {

    @Test
    void organizacaoValida() {
        Organization org = new Organization(UUID.randomUUID(), "Escola Alfa", "escola-alfa",
                OrganizationStatus.ACTIVE);

        assertEquals("escola-alfa", org.slug());
        assertEquals(OrganizationStatus.ACTIVE, org.status());
    }

    @Test
    void nomeInvalidoLancaExcecao() {
        UUID id = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,
                () -> new Organization(id, null, "escola-alfa", OrganizationStatus.ACTIVE));
        assertThrows(IllegalArgumentException.class,
                () -> new Organization(id, "  ", "escola-alfa", OrganizationStatus.ACTIVE));
        assertThrows(IllegalArgumentException.class,
                () -> new Organization(id, "x".repeat(201), "escola-alfa",
                        OrganizationStatus.ACTIVE));
    }

    @Test
    void slugInvalidoLancaExcecao() {
        UUID id = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,
                () -> new Organization(id, "Escola", null, OrganizationStatus.ACTIVE));
        assertThrows(IllegalArgumentException.class,
                () -> new Organization(id, "Escola", "Escola_Alfa", OrganizationStatus.ACTIVE));
        assertThrows(IllegalArgumentException.class,
                () -> new Organization(id, "Escola", "a", OrganizationStatus.ACTIVE));
    }

    @Test
    void camposObrigatoriosNaoNulos() {
        assertThrows(NullPointerException.class,
                () -> new Organization(null, "Escola", "escola", OrganizationStatus.ACTIVE));
        assertThrows(NullPointerException.class,
                () -> new Organization(UUID.randomUUID(), "Escola", "escola", null));
    }
}

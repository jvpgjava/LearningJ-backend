package br.org.educacao.gateway.bff;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ReturnUrlValidatorTest {

    @Test
    void aceitaCaminhosRelativos() {
        assertTrue(ReturnUrlValidator.isValid("/"));
        assertTrue(ReturnUrlValidator.isValid("/app"));
        assertTrue(ReturnUrlValidator.isValid("/app/perfil"));
        assertTrue(ReturnUrlValidator.isValid("/app/perfil?aba=acessos"));
        assertTrue(ReturnUrlValidator.isValid("/entrar?next=/app"));
    }

    @Test
    void rejeitaUrlsAbsolutasEEsquemas() {
        assertFalse(ReturnUrlValidator.isValid(null));
        assertFalse(ReturnUrlValidator.isValid(""));
        assertFalse(ReturnUrlValidator.isValid("app/perfil"));
        assertFalse(ReturnUrlValidator.isValid("https://evil.example/x"));
        assertFalse(ReturnUrlValidator.isValid("http://evil.example/"));
        assertFalse(ReturnUrlValidator.isValid("javascript:alert(1)"));
        assertFalse(ReturnUrlValidator.isValid("//evil.example/x"));
        assertFalse(ReturnUrlValidator.isValid("/\\evil.example/x"));
        assertFalse(ReturnUrlValidator.isValid("/app\\perfil"));
        assertFalse(ReturnUrlValidator.isValid("/app\n/perfil"));
    }
}

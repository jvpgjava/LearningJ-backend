package br.org.educacao.education.path.domain.model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PortfolioUrlTest {

    @Test
    void aceitaHttpsPublico() {
        assertDoesNotThrow(() -> new PortfolioUrl("https://github.com/jvpgjava/projeto"));
        assertDoesNotThrow(() -> new PortfolioUrl("https://8.8.8.8/projeto"));
    }

    @Test
    void rejeitaHttpELocal() {
        assertThrows(IllegalArgumentException.class,
                () -> new PortfolioUrl("http://exemplo.com/projeto"));
        assertThrows(IllegalArgumentException.class,
                () -> new PortfolioUrl("https://localhost:8080/projeto"));
        assertThrows(IllegalArgumentException.class,
                () -> new PortfolioUrl("https://192.168.0.10/projeto"));
        assertThrows(IllegalArgumentException.class,
                () -> new PortfolioUrl("https://10.0.0.5/projeto"));
        assertThrows(IllegalArgumentException.class,
                () -> new PortfolioUrl("https://169.254.169.254/latest/meta-data/"));
        assertThrows(IllegalArgumentException.class,
                () -> new PortfolioUrl("https://user:senha@exemplo.com/"));
        assertThrows(IllegalArgumentException.class,
                () -> new PortfolioUrl("https://172.16.5.4/projeto"));
        assertThrows(IllegalArgumentException.class,
                () -> new PortfolioUrl("https://127.0.0.1/projeto"));
        assertThrows(IllegalArgumentException.class,
                () -> new PortfolioUrl("https://[::1]/projeto"));
        assertThrows(IllegalArgumentException.class,
                () -> new PortfolioUrl("https://172.31.0.1/projeto"));
        assertThrows(IllegalArgumentException.class,
                () -> new PortfolioUrl("https://256.1.1.1/projeto"));
    }
}

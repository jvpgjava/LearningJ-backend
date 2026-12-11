package br.org.educacao.gateway.security;

import br.org.educacao.gateway.GatewayTestOAuth2Config;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Testes de enforcement sem TCP real: rodam no cliente mock (em processo).
 * Os testes que exigem o proxy reverso para um upstream real estão em
 * {@link ProxyAuthIT} (ambiente real, TCP liberado).
 */
@SpringBootTest(properties = {
        "SESSION_STORE_TYPE=none",
        "RATE_LIMIT_STORE=in-memory",
        "learningj.rate-limit.login-per-minute=1000",
        "learningj.cors.allowed-origins="})
@Import(GatewayTestOAuth2Config.class)
@AutoConfigureWebTestClient
class ProxyAuthTest {

    @Autowired
    WebTestClient webTestClient;

    @Test
    void rotaProtegidaSemAutenticacaoRetorna401() {
        webTestClient.get().uri("/api/v1/me/permissions")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.code").isEqualTo("unauthorized");
    }

    @Test
    void rotaInternaNaoEPublica() {
        webTestClient.post().uri("/internal/v1/access/check")
                .exchange()
                .expectStatus().isNotFound();
    }
}

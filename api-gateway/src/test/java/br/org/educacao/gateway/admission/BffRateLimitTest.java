package br.org.educacao.gateway.admission;

import br.org.educacao.gateway.GatewayTestOAuth2Config;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(properties = {
        "SESSION_STORE_TYPE=none",
        "RATE_LIMIT_STORE=in-memory",
        "learningj.rate-limit.login-per-minute=3",
        "learningj.rate-limit.login-window-seconds=60",
        "learningj.cors.allowed-origins="})
@Import(GatewayTestOAuth2Config.class)
@AutoConfigureWebTestClient
class BffRateLimitTest {

    @Autowired
    WebTestClient webTestClient;

    @Test
    void loginExcedeQuotaRetorna429ComRetryAfter() {
        for (int i = 0; i < 3; i++) {
            webTestClient.get().uri("/bff/login")
                    .exchange()
                    .expectStatus().isFound();
        }
        webTestClient.get().uri("/bff/login")
                .exchange()
                .expectStatus().isEqualTo(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS)
                .expectHeader().exists("Retry-After")
                .expectBody()
                .jsonPath("$.code").isEqualTo("rate_limited");
    }
}

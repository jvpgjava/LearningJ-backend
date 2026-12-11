package br.org.educacao.gateway.edge;

import br.org.educacao.gateway.GatewayTestOAuth2Config;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(properties = {
        "SESSION_STORE_TYPE=none",
        "RATE_LIMIT_STORE=in-memory",
        "learningj.cors.allowed-origins=http://localhost:4200"})
@Import(GatewayTestOAuth2Config.class)
@AutoConfigureWebTestClient
class SecurityHeadersTest {

    @Autowired
    WebTestClient webTestClient;

    @Test
    void rotaDesconhecidaTemProblemDetailsECabecalhosDeSeguranca() {
        webTestClient.get().uri("/api/v1/inexistente")
                .exchange()
                .expectStatus().isNotFound()
                .expectHeader().exists("Content-Security-Policy")
                .expectHeader().exists("Strict-Transport-Security")
                .expectHeader().valueEquals("X-Content-Type-Options", "nosniff")
                .expectHeader().exists("X-Request-Id")
                .expectBody()
                .jsonPath("$.code").isEqualTo("route_not_found")
                .jsonPath("$.traceId").exists()
                .jsonPath("$.stackTrace").doesNotExist();
    }

    @Test
    void requestIdPropagadoQuandoEnviado() {
        webTestClient.get().uri("/api/v1/inexistente")
                .header("X-Request-Id", "req-123")
                .exchange()
                .expectHeader().valueEquals("X-Request-Id", "req-123");
    }

    @Test
    void preflightDeOrigemPermitidaRecebeAllowOriginExato() {
        // URI absoluta com porta: o mock WebTestClient usa http://localhost
        // sem porta por padrão, e o Spring 7 rejeita a origem como malformada
        // quando a URI da requisição não tem porta definida.
        webTestClient.options().uri("http://localhost:8080/api/v1/me")
                .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
                        "http://localhost:4200");
    }

    @Test
    void preflightDeOrigemNaoPermitidaNaoRecebeAllowOrigin() {
        webTestClient.options().uri("http://localhost:8080/api/v1/me")
                .header(HttpHeaders.ORIGIN, "http://malicioso.test")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange()
                .expectHeader().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }

    @Test
    void wildcardComCredenciaisERejeitadoNaConfiguracao() {
        assertThrows(IllegalStateException.class,
                () -> new CorsConfig().corsWebFilter(List.of("*")));
    }
}

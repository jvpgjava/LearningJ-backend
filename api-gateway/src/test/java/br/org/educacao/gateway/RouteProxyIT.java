package br.org.educacao.gateway;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(properties = {
        "SESSION_STORE_TYPE=none",
        "RATE_LIMIT_STORE=in-memory",
        "learningj.rate-limit.login-per-minute=1000",
        "learningj.cors.allowed-origins="})
@Import(GatewayTestOAuth2Config.class)
@EnabledIfSystemProperty(named = "learningj.it.enabled", matches = "true")
class RouteProxyIT {

    private static HttpServer stub;

    @Autowired
    ApplicationContext context;

    WebTestClient webTestClient;

    /**
     * Cliente construído com {@code springSecurity()}: sem ele, o
     * {@code mockJwt()} instala apenas o filtro que prepara a autenticação,
     * mas não o que a injeta no contexto reativo (MutatorFilter).
     */
    @BeforeEach
    void buildClient() {
        webTestClient = WebTestClient.bindToApplicationContext(context)
                .apply(springSecurity())
                .build();
    }

    @BeforeAll
    static void startStub() throws IOException {
        stub = HttpServer.create(new InetSocketAddress(0), 0);
        stub.createContext("/", exchange -> {
            byte[] body = "stub-ok".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        stub.start();
    }

    @AfterAll
    static void stopStub() {
        stub.stop(0);
    }

    @DynamicPropertySource
    static void upstreamUrls(DynamicPropertyRegistry registry) {
        registry.add("IDENTITY_SERVICE_URL", () -> "http://localhost:" + stub.getAddress().getPort());
        registry.add("EDUCATION_SERVICE_URL", () -> "http://localhost:" + stub.getAddress().getPort());
        registry.add("COMMUNITY_SERVICE_URL", () -> "http://localhost:" + stub.getAddress().getPort());
        registry.add("KNOWLEDGE_SERVICE_URL", () -> "http://localhost:" + stub.getAddress().getPort());
        registry.add("AI_SERVICE_URL", () -> "http://localhost:" + stub.getAddress().getPort());
    }

    @Test
    void rotaPublicaEncaminhaParaIdentity() {
        webTestClient.mutateWith(mockJwt())
                .get().uri("/api/v1/me/permissions")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("stub-ok");
    }

    @Test
    void rotaDeConhecimentoTemPrecedenciaSobreMaterials() {
        webTestClient.mutateWith(mockJwt())
                .get().uri("/api/v1/materials/123/index-status")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("stub-ok");
    }
}

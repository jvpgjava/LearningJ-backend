package br.org.educacao.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(properties = {
        "SESSION_STORE_TYPE=none",
        "RATE_LIMIT_STORE=in-memory",
        "learningj.cors.allowed-origins="})
@Import(GatewayTestOAuth2Config.class)
@AutoConfigureWebTestClient
class RouteTest {

    @Autowired
    WebTestClient webTestClient;

    @Autowired
    RouteLocator routeLocator;


    @Test
    void rotasEstaticasEstaoDefinidasComPrecedenciaCorreta() {
        List<Route> routes = routeLocator.getRoutes().collectList().block();
        assertTrue(routes != null && !routes.isEmpty());
        Map<String, Route> byId = routes.stream()
                .collect(Collectors.toMap(Route::getId, Function.identity()));
        assertEquals("http://localhost:8084", byId.get("knowledge-index-status").getUri().toString());
        assertEquals(5, byId.get("knowledge-index-status").getOrder());
        assertEquals("http://localhost:8082", byId.get("education-materials").getUri().toString());
        assertEquals(24, byId.get("education-materials").getOrder());
        assertEquals("http://localhost:8082",
                byId.get("education-creator-dashboard").getUri().toString());
        assertEquals(35, byId.get("education-creator-dashboard").getOrder());
        assertEquals("http://localhost:8082",
                byId.get("education-creator-review-queue").getUri().toString());
        assertEquals(36, byId.get("education-creator-review-queue").getOrder());
        assertEquals("http://localhost:8082",
                byId.get("education-creator-attempts").getUri().toString());
        assertEquals(37, byId.get("education-creator-attempts").getOrder());
        assertEquals("http://localhost:8082",
                byId.get("education-me-bookmarks").getUri().toString());
        assertEquals(38, byId.get("education-me-bookmarks").getOrder());
        assertTrue(byId.get("education-creator-dashboard").getPredicate().toString()
                .contains("/api/v1/creator/dashboard"));
        assertTrue(byId.get("education-me-bookmarks").getPredicate().toString()
                .contains("/api/v1/me/bookmarks"));
        assertTrue(byId.get("knowledge-index-status").getOrder()
                < byId.get("education-materials").getOrder());
        assertEquals("http://localhost:8081", byId.get("identity-me").getUri().toString());
        assertEquals(10, byId.get("identity-me").getOrder());
        assertEquals("http://localhost:8081", byId.get("identity-admin-users").getUri().toString());
        assertEquals(16, byId.get("identity-admin-users").getOrder());
        assertEquals("http://localhost:8081", byId.get("identity-admin-audit").getUri().toString());
        assertEquals(17, byId.get("identity-admin-audit").getOrder());
        assertTrue(byId.get("identity-me").getPredicate().toString()
                .contains("/api/v1/me/logout"));
        assertEquals("http://localhost:8084", byId.get("knowledge-reindex").getUri().toString());
        assertEquals(6, byId.get("knowledge-reindex").getOrder());
        assertTrue(byId.get("knowledge-reindex").getPredicate().toString()
                .contains("/api/v1/creator/materials/*/reindex"));
        assertEquals("http://localhost:8085", byId.get("ai").getUri().toString());
        assertEquals(60, byId.get("ai").getOrder());
        assertTrue(byId.get("ai").getPredicate().toString().contains("/api/v1/ai"));
        assertEquals("http://localhost:8085", byId.get("ai-admin").getUri().toString());
        assertTrue(byId.get("ai-admin").getPredicate().toString()
                .contains("/api/v1/admin/ai"));
        assertTrue(byId.get("ai").getFilters().toString().contains("RateLimit"));
        assertTrue(byId.get("knowledge-reindex").getFilters().toString()
                .contains("RateLimit"));
        assertTrue(routes.stream().noneMatch(route ->
                route.getPredicate().toString().contains("/internal")
                        || route.getPredicate().toString().contains("/actuator")));
    }

    @Test
    void rotaDesconhecidaRetorna404() {
        webTestClient.get().uri("/api/v1/inexistente")
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void rotaInternaNaoEPublica() {
        webTestClient.post().uri("/internal/v1/access/check")
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void actuatorNaoERoteado() {
        webTestClient.get().uri("/actuator/env")
                .exchange()
                .expectStatus().isNotFound();
    }
}

package br.org.educacao.gateway.bff;

import br.org.educacao.gateway.GatewayTestOAuth2Config;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(properties = {
        "SESSION_STORE_TYPE=none",
        "RATE_LIMIT_STORE=in-memory",
        "learningj.rate-limit.login-per-minute=1000",
        "learningj.cors.allowed-origins="})
@Import(GatewayTestOAuth2Config.class)
class BffControllerTest {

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

    @Test
    void loginRedirecionaParaAuthorizationEndpoint() {
        webTestClient.get().uri("/bff/login")
                .exchange()
                .expectStatus().isFound()
                .expectHeader().valueEquals(HttpHeaders.LOCATION,
                        "/oauth2/authorization/learningj-web");
    }

    @Test
    void sessionSemAutenticacaoRetorna401() {
        webTestClient.get().uri("/bff/session")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void sessionComBearerRetornaSujeitoSemTokens() {
        webTestClient.mutateWith(mockJwt())
                .get().uri("/bff/session")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.authenticated").isEqualTo(true)
                .jsonPath("$.subject").isEqualTo("user")
                .jsonPath("$.accessToken").doesNotExist()
                .jsonPath("$.refreshToken").doesNotExist();
    }

    @Test
    void csrfGeraTokenECookieLegivel() {
        webTestClient.mutateWith(mockJwt())
                .get().uri("/bff/csrf")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.csrfToken").exists()
                .consumeWith(result -> {
                    String setCookie = result.getResponseHeaders().getFirst(HttpHeaders.SET_COOKIE);
                    assertNotNull(setCookie);
                    assertTrue(setCookie.startsWith("XSRF-TOKEN="));
                    assertTrue(!setCookie.contains("HttpOnly"));
                });
    }

    @Test
    void logoutSemCsrfComCookieDeSessaoRetorna403() {
        webTestClient.mutateWith(mockJwt())
                .post().uri("/bff/logout")
                .cookie("LEARNINGJ_SESSION", "sessao-teste")
                .exchange()
                .expectStatus().isForbidden()
                .expectBody()
                .jsonPath("$.code").isEqualTo("csrf_invalid");
    }

    @Test
    void logoutComCsrfValidoEncerraSessao() {
        var csrf = webTestClient.mutateWith(mockJwt())
                .get().uri("/bff/csrf")
                .exchange()
                .expectStatus().isOk()
                .returnResult(String.class);
        String token = csrf.getResponseBody()
                .map(body -> body.split("\"")[3])
                .blockFirst();
        String xsrfCookie = csrf.getResponseHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertNotNull(token);
        assertNotNull(xsrfCookie);
        String xsrfPair = xsrfCookie.split(";", 2)[0];

        webTestClient.mutateWith(mockJwt())
                .post().uri("/bff/logout")
                .header(HttpHeaders.COOKIE, "LEARNINGJ_SESSION=sessao-teste; " + xsrfPair)
                .header("X-CSRF-TOKEN", token)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.loggedOut").isEqualTo("true");
    }
}

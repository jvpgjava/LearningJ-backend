package br.org.educacao.gateway.bff;

import br.org.educacao.gateway.GatewayTestOAuth2Config;
import br.org.educacao.gateway.bff.IdentityProfileClient;
import br.org.educacao.gateway.bff.IdentityProfileClient.IdentityProfile;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockAuthentication;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.ReactiveOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@SpringBootTest(properties = {
        "SESSION_STORE_TYPE=none",
        "RATE_LIMIT_STORE=in-memory",
        "learningj.rate-limit.login-per-minute=1000",
        "learningj.cors.allowed-origins="})
@Import(GatewayTestOAuth2Config.class)
class BffControllerTest {

    @Autowired
    ApplicationContext context;

    @MockitoBean
    IdentityProfileClient identityClient;

    @MockitoBean
    ReactiveOAuth2AuthorizedClientService authorizedClients;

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
        when(identityClient.fetchProfile(anyString())).thenReturn(Mono.empty());
        when(identityClient.revokeToken(anyString())).thenReturn(Mono.empty());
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
    void loginComReturnUrlValidoRedirecionaParaAuthorizationEndpoint() {
        webTestClient.get().uri("/bff/login?returnUrl=/app/perfil")
                .exchange()
                .expectStatus().isFound()
                .expectHeader().valueEquals(HttpHeaders.LOCATION,
                        "/oauth2/authorization/learningj-web");
    }

    @Test
    void loginComReturnUrlAbsolutoRetorna400() {
        webTestClient.get().uri("/bff/login?returnUrl=https://evil.example/x")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("http_400");
    }

    @Test
    void loginComReturnUrlDeOutroHostRelativoRetorna400() {
        webTestClient.get().uri("/bff/login?returnUrl=//evil.example/x")
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void sessionComOAuth2RetornaUsuarioDoIdentity() {
        UUID profileId = UUID.randomUUID();
        stubAuthorizedClient("tok-123");
        when(identityClient.fetchProfile("tok-123")).thenReturn(Mono.just(
                new IdentityProfile(profileId, "ana@test.local", "Ana", List.of("TEACHER"))));

        webTestClient.mutateWith(mockAuthentication(oauthToken()))
                .get().uri("/bff/session")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.authenticated").isEqualTo(true)
                .jsonPath("$.subject").isEqualTo("ana")
                .jsonPath("$.expiresAt").exists()
                .jsonPath("$.user.id").isEqualTo(profileId.toString())
                .jsonPath("$.user.email").isEqualTo("ana@test.local")
                .jsonPath("$.user.displayName").isEqualTo("Ana")
                .jsonPath("$.user.roles[0]").isEqualTo("TEACHER")
                .jsonPath("$.accessToken").doesNotExist()
                .jsonPath("$.refreshToken").doesNotExist();
    }

    @Test
    void sessionComIdentityIndisponivelDegradaSemInventarDados() {
        stubAuthorizedClient("tok-123");
        when(identityClient.fetchProfile(anyString())).thenReturn(Mono.empty());

        webTestClient.mutateWith(mockAuthentication(oauthToken()))
                .get().uri("/bff/session")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.authenticated").isEqualTo(true)
                .jsonPath("$.subject").isEqualTo("ana")
                .jsonPath("$.expiresAt").exists()
                .jsonPath("$.user").doesNotExist()
                .jsonPath("$.profileError").isEqualTo("identity_unavailable");
    }

    @Test
    void logoutComOAuth2RevogaTokenNoIdentity() {
        stubAuthorizedClient("tok-123");
        when(identityClient.revokeToken("tok-123")).thenReturn(Mono.empty());
        var csrf = webTestClient.mutateWith(mockAuthentication(oauthToken()))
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

        webTestClient.mutateWith(mockAuthentication(oauthToken()))
                .post().uri("/bff/logout")
                .header(HttpHeaders.COOKIE, "LEARNINGJ_SESSION=sessao-teste; " + xsrfPair)
                .header("X-CSRF-TOKEN", token)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.loggedOut").isEqualTo("true");
        verify(identityClient).revokeToken("tok-123");
    }

    private OAuth2AuthenticationToken oauthToken() {
        OAuth2User principal = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                Map.of("preferred_username", "ana", "name", "Ana"),
                "preferred_username");
        return new OAuth2AuthenticationToken(principal,
                List.of(new SimpleGrantedAuthority("ROLE_USER")), "learningj-web");
    }

    private void stubAuthorizedClient(String tokenValue) {
        OAuth2AccessToken accessToken = new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER, tokenValue,
                Instant.now().minusSeconds(60), Instant.now().plusSeconds(600));
        OAuth2AuthorizedClient client = Mockito.mock(OAuth2AuthorizedClient.class);
        when(client.getAccessToken()).thenReturn(accessToken);
        when(authorizedClients.loadAuthorizedClient(anyString(), anyString()))
                .thenReturn(Mono.just(client));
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

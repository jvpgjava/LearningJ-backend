package br.org.educacao.gateway.bff;

import java.net.URI;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.server.csrf.CookieServerCsrfTokenRepository;
import org.springframework.security.web.server.csrf.ServerCsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * BFF web: login/logout por sessão. Access/refresh tokens nunca chegam ao
 * JavaScript: ficam no servidor (sessão Redis + authorized client).
 */
@RestController
@RequestMapping("/bff")
public class BffController {

    private final String webClientRegistrationId;
    private final String keycloakLogoutUrl;
    private final String postLogoutRedirectUri;
    private final ServerCsrfTokenRepository csrfTokenRepository =
            CookieServerCsrfTokenRepository.withHttpOnlyFalse();

    public BffController(
            @Value("${oidc.web-client-registration-id:learningj-web}") String webClientRegistrationId,
            @Value("${oidc.logout-url:}") String keycloakLogoutUrl,
            @Value("${oidc.post-logout-redirect-uri:http://localhost:4200/}") String postLogoutRedirectUri) {
        this.webClientRegistrationId = webClientRegistrationId;
        this.keycloakLogoutUrl = keycloakLogoutUrl;
        this.postLogoutRedirectUri = postLogoutRedirectUri;
    }

    @GetMapping("/login")
    public Mono<ResponseEntity<Void>> login() {
        return Mono.just(ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create("/oauth2/authorization/" + webClientRegistrationId))
                .build());
    }

    @PostMapping("/logout")
    public Mono<ResponseEntity<Map<String, String>>> logout(ServerWebExchange exchange) {
        return exchange.getSession()
                .doOnNext(session -> session.invalidate())
                .then(Mono.fromSupplier(() -> {
                    String logoutUrl = keycloakLogoutUrl.isBlank() ? null : keycloakLogoutUrl
                            + "?post_logout_redirect_uri=" + postLogoutRedirectUri;
                    ResponseCookie cleared = ResponseCookie.from("LEARNINGJ_SESSION", "")
                            .maxAge(0).path("/").httpOnly(true).secure(true).sameSite("Lax")
                            .build();
                    return ResponseEntity.ok()
                            .header("Set-Cookie", cleared.toString())
                            .body(logoutUrl == null
                                    ? Map.of("loggedOut", "true")
                                    : Map.of("loggedOut", "true", "logoutUrl", logoutUrl));
                }));
    }

    @GetMapping("/session")
    public Mono<ResponseEntity<Map<String, Object>>> session() {
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .filter(Authentication::isAuthenticated)
                .map(authentication -> ResponseEntity.ok(sessionBody(authentication)))
                .defaultIfEmpty(ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }

    /**
     * Lê a autenticação do contexto reativo de segurança (onde a cadeia de
     * segurança a publica) em vez do argumento do método: o argumento é
     * resolvido via {@code exchange.getPrincipal()}, que não enxerga
     * autenticações presentes apenas no contexto reativo.
     */
    private Map<String, Object> sessionBody(Authentication authentication) {
        if (authentication instanceof OAuth2AuthenticationToken oauth) {
            Map<String, Object> attributes = oauth.getPrincipal().getAttributes();
            return Map.of(
                    "authenticated", true,
                    "subject", oauth.getName(),
                    "displayName", attributes.getOrDefault("name",
                            attributes.getOrDefault("preferred_username", "")),
                    "expiresAt", "");
        }
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            return Map.of(
                    "authenticated", true,
                    "subject", jwt.getSubject(),
                    "displayName", jwt.getClaimAsString("name") == null
                            ? "" : jwt.getClaimAsString("name"),
                    "expiresAt", jwt.getExpiresAt() == null
                            ? "" : jwt.getExpiresAt().toString());
        }
        return Map.of(
                "authenticated", true,
                "subject", authentication.getName(),
                "displayName", "",
                "expiresAt", "");
    }

    @GetMapping("/csrf")
    public Mono<ResponseEntity<Map<String, String>>> csrf(ServerWebExchange exchange) {
        return csrfTokenRepository.generateToken(exchange)
                .flatMap(token -> csrfTokenRepository.saveToken(exchange, token)
                        .thenReturn(ResponseEntity.ok(Map.of("csrfToken", token.getToken()))));
    }
}

package br.org.educacao.gateway.bff;

import br.org.educacao.gateway.bff.IdentityProfileClient.IdentityProfile;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.ReactiveOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.server.csrf.CookieServerCsrfTokenRepository;
import org.springframework.security.web.server.csrf.ServerCsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * BFF web: login/logout por sessão. Access/refresh tokens nunca chegam ao
 * JavaScript: ficam no servidor (sessão Redis + authorized client).
 */
@RestController
@RequestMapping("/bff")
public class BffController {

    private static final Logger log = LoggerFactory.getLogger(BffController.class);

    private final String webClientRegistrationId;
    private final String keycloakLogoutUrl;
    private final String postLogoutRedirectUri;
    private final ReactiveOAuth2AuthorizedClientService authorizedClients;
    private final IdentityProfileClient identityClient;
    private final ServerCsrfTokenRepository csrfTokenRepository =
            CookieServerCsrfTokenRepository.withHttpOnlyFalse();

    public BffController(
            @Value("${oidc.web-client-registration-id:learningj-web}") String webClientRegistrationId,
            @Value("${oidc.logout-url:}") String keycloakLogoutUrl,
            @Value("${oidc.post-logout-redirect-uri:http://localhost:4200/}") String postLogoutRedirectUri,
            ReactiveOAuth2AuthorizedClientService authorizedClients,
            IdentityProfileClient identityClient) {
        this.webClientRegistrationId = webClientRegistrationId;
        this.keycloakLogoutUrl = keycloakLogoutUrl;
        this.postLogoutRedirectUri = postLogoutRedirectUri;
        this.authorizedClients = authorizedClients;
        this.identityClient = identityClient;
    }

    @GetMapping("/login")
    public Mono<ResponseEntity<Void>> login(
            @RequestParam(value = "returnUrl", required = false) String returnUrl,
            ServerWebExchange exchange) {
        if (returnUrl != null && !ReturnUrlValidator.isValid(returnUrl)) {
            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "returnUrl inválido"));
        }
        Mono<Void> store = returnUrl == null ? Mono.empty()
                : exchange.getSession()
                        .doOnNext(session -> session.getAttributes().put(
                                BffLoginSuccessHandler.RETURN_URL_SESSION_ATTRIBUTE, returnUrl))
                        .then();
        return store.thenReturn(ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create("/oauth2/authorization/" + webClientRegistrationId))
                .build());
    }

    @PostMapping("/logout")
    public Mono<ResponseEntity<Map<String, String>>> logout(ServerWebExchange exchange) {
        return revokeAccessToken()
                .then(exchange.getSession())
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

    /**
     * Revoga o access token no identity-service (POST /api/v1/me/logout)
     * antes de invalidar a sessão local. Falha de revogação não impede
     * o logout local: o erro é logado e a sessão é invalidada mesmo
     * assim (fail-closed local; o cliente recebe só o resultado do
     * logout, sem o motivo interno).
     */
    private Mono<Void> revokeAccessToken() {
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .filter(authentication -> authentication instanceof OAuth2AuthenticationToken)
                .cast(OAuth2AuthenticationToken.class)
                .flatMap(oauth -> authorizedClients.<OAuth2AuthorizedClient>loadAuthorizedClient(
                        oauth.getAuthorizedClientRegistrationId(), oauth.getName()))
                .map(OAuth2AuthorizedClient::getAccessToken)
                .map(OAuth2AccessToken::getTokenValue)
                .flatMap(identityClient::revokeToken)
                .doOnError(error -> log.warn("revogação do token no logout falhou: {}",
                        error.toString()))
                .onErrorResume(error -> Mono.empty());
    }

    @GetMapping("/session")
    public Mono<ResponseEntity<Map<String, Object>>> session() {
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .filter(Authentication::isAuthenticated)
                .flatMap(this::sessionBody)
                .defaultIfEmpty(ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }

    /**
     * Lê a autenticação do contexto reativo de segurança (onde a cadeia de
     * segurança a publica) em vez do argumento do método: o argumento é
     * resolvido via {@code exchange.getPrincipal()}, que não enxerga
     * autenticações presentes apenas no contexto reativo.
     *
     * O perfil ({@code user}) vem do identity-service (GET /api/v1/me,
     * com token relay) e traz dados reais: id do perfil, email e roles.
     * Se o identity-service estiver indisponível, a sessão degrada com
     * honestidade ({@code profileError: "identity_unavailable"}, sem
     * {@code user}) em vez de inventar dados. {@code expiresAt} é o
     * {@code exp} real do access token, em ISO-8601, e é omitido quando
     * não há expiração determinável — nunca string vazia.
     */
    private Mono<ResponseEntity<Map<String, Object>>> sessionBody(Authentication authentication) {
        String subject;
        String displayName;
        Mono<AccessToken> token;
        if (authentication instanceof OAuth2AuthenticationToken oauth) {
            Map<String, Object> attributes = oauth.getPrincipal().getAttributes();
            subject = oauth.getName();
            displayName = (String) attributes.getOrDefault("name",
                    attributes.getOrDefault("preferred_username", ""));
            token = authorizedClients
                    .<OAuth2AuthorizedClient>loadAuthorizedClient(
                            oauth.getAuthorizedClientRegistrationId(), oauth.getName())
                    .map(client -> new AccessToken(client.getAccessToken().getTokenValue(),
                            client.getAccessToken().getExpiresAt()))
                    .onErrorResume(error -> Mono.empty());
        } else if (authentication.getPrincipal() instanceof Jwt jwt) {
            subject = jwt.getSubject();
            displayName = jwt.getClaimAsString("name") == null
                    ? "" : jwt.getClaimAsString("name");
            token = Mono.just(new AccessToken(jwt.getTokenValue(), jwt.getExpiresAt()));
        } else {
            subject = authentication.getName();
            displayName = "";
            token = Mono.empty();
        }
        return token
                .flatMap(access -> identityClient.fetchProfile(access.value())
                        .map(profile -> ResponseEntity.ok(fullBody(subject, displayName,
                                access.expiresAt(), profile)))
                        .defaultIfEmpty(ResponseEntity.ok(
                                degradedBody(subject, displayName, access.expiresAt()))))
                .defaultIfEmpty(ResponseEntity.ok(degradedBody(subject, displayName, null)));
    }

    private Map<String, Object> fullBody(String subject, String displayName,
                                         Instant expiresAt, IdentityProfile profile) {
        Map<String, Object> user = new LinkedHashMap<>();
        user.put("id", profile.id().toString());
        if (profile.email() != null) {
            user.put("email", profile.email());
        }
        user.put("displayName", profile.displayName() != null
                ? profile.displayName() : displayName);
        user.put("roles", profile.roles());
        Map<String, Object> body = baseBody(subject, displayName, expiresAt);
        body.put("user", user);
        return body;
    }

    private Map<String, Object> degradedBody(String subject, String displayName,
                                             Instant expiresAt) {
        Map<String, Object> body = baseBody(subject, displayName, expiresAt);
        body.put("profileError", "identity_unavailable");
        return body;
    }

    private Map<String, Object> baseBody(String subject, String displayName,
                                         Instant expiresAt) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("authenticated", true);
        body.put("subject", subject);
        body.put("displayName", displayName);
        if (expiresAt != null) {
            body.put("expiresAt", expiresAt.toString());
        }
        return body;
    }

    @GetMapping("/csrf")
    public Mono<ResponseEntity<Map<String, String>>> csrf(ServerWebExchange exchange) {
        return csrfTokenRepository.generateToken(exchange)
                .flatMap(token -> csrfTokenRepository.saveToken(exchange, token)
                        .thenReturn(ResponseEntity.ok(Map.of("csrfToken", token.getToken()))));
    }

    private record AccessToken(String value, Instant expiresAt) {
    }
}

package br.org.educacao.gateway.security;

import br.org.educacao.gateway.bff.BffLoginSuccessHandler;
import jakarta.annotation.PostConstruct;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * Cadeia de segurança do gateway. A autorização por rota fica com o filtro
 * de enforcement (só executa para rotas existentes, preservando 404 para
 * caminhos desconhecidos); aqui configuram-se autenticação OIDC web (BFF),
 * bearer mobile (resource server) e a sessão (Redis, via application.yml).
 * CSRF é aplicado pelo CsrfWebFilter apenas a requisições com cookie de
 * sessão, nunca a bearer.
 */
@Configuration
public class SecurityConfig {

    private final String issuerUri;
    private final List<String> audiences;
    private final BffLoginSuccessHandler loginSuccessHandler;

    public SecurityConfig(@Value("${oidc.issuer-uri:}") String issuerUri,
                          @Value("${oidc.audiences:learningj-identity}") List<String> audiences,
                          BffLoginSuccessHandler loginSuccessHandler) {
        this.issuerUri = issuerUri;
        this.audiences = audiences;
        this.loginSuccessHandler = loginSuccessHandler;
    }

    @PostConstruct
    void requireIssuerUri() {
        if (issuerUri == null || issuerUri.isBlank()) {
            throw new IllegalStateException("OIDC_ISSUER_URI não configurado");
        }
    }

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(csrf -> csrf.disable())
                .authorizeExchange(exchanges -> exchanges.anyExchange().permitAll())
                .oauth2Login(oauth2 -> oauth2.authenticationSuccessHandler(loginSuccessHandler))
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtDecoder(jwtDecoder())))
                .logout(logout -> logout.disable())
                .build();
    }

    @Bean
    ReactiveJwtDecoder jwtDecoder() {
        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder
                .withIssuerLocation(issuerUri).build();
        OAuth2TokenValidator<Jwt> audienceValidator =
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                        aud -> aud != null && aud.containsAll(audiences));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuerUri), audienceValidator));
        return decoder;
    }
}

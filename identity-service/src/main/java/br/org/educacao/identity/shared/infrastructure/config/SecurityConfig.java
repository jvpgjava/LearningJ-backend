package br.org.educacao.identity.shared.infrastructure.config;

import br.org.educacao.identity.shared.application.port.out.RevokedTokenRepository;
import br.org.educacao.identity.shared.infrastructure.security.InternalServiceAuthFilter;
import br.org.educacao.identity.shared.infrastructure.security.RevocationAwareJwtDecoder;
import jakarta.annotation.PostConstruct;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final String issuerUri;
    private final List<String> audiences;
    private final String serviceToken;

    public SecurityConfig(@Value("${oidc.issuer-uri:}") String issuerUri,
                          @Value("${oidc.audiences:learningj-identity}") List<String> audiences,
                          @Value("${internal.service-token:}") String serviceToken) {
        this.issuerUri = issuerUri;
        this.audiences = audiences;
        this.serviceToken = serviceToken;
    }

    @PostConstruct
    void requireIssuerUri() {
        if (issuerUri == null || issuerUri.isBlank()) {
            throw new IllegalStateException("OIDC_ISSUER_URI não configurado");
        }
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new InternalServiceAuthFilter(serviceToken),
                        BasicAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health").permitAll()
                        .requestMatchers("/internal/**").authenticated()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    @Lazy
    JwtDecoder jwtDecoder(RevokedTokenRepository revokedTokens) {
        NimbusJwtDecoder delegate = JwtDecoders.fromIssuerLocation(issuerUri);
        OAuth2TokenValidator<Jwt> audienceValidator =
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                        aud -> aud != null && aud.containsAll(audiences));
        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuerUri), audienceValidator);
        delegate.setJwtValidator(validator);
        return new RevocationAwareJwtDecoder(delegate, revokedTokens);
    }
}

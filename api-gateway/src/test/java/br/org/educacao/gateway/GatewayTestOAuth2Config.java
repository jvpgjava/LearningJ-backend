package br.org.educacao.gateway;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;

/**
 * Registro OAuth2 construído à mão para os testes: o application.yml usa
 * issuer-uri (discovery OIDC), que exige um Keycloak acessível na subida do
 * contexto. Aqui os endpoints são explícitos e nenhuma chamada HTTP acontece.
 */
@TestConfiguration
public class GatewayTestOAuth2Config {

    private static final String REALM = "http://localhost:18080/realms/learningj";

    @Bean
    @Primary
    ReactiveClientRegistrationRepository testClientRegistrationRepository() {
        ClientRegistration registration = ClientRegistration.withRegistrationId("learningj-web")
                .clientId("learningj-web")
                .clientSecret("test-secret")
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                .scope("openid", "profile", "email")
                .authorizationUri(REALM + "/protocol/openid-connect/auth")
                .tokenUri(REALM + "/protocol/openid-connect/token")
                .userInfoUri(REALM + "/protocol/openid-connect/userinfo")
                .userNameAttributeName("preferred_username")
                .jwkSetUri(REALM + "/protocol/openid-connect/certs")
                .issuerUri(REALM)
                .clientName("learningj-web")
                .build();
        return new InMemoryReactiveClientRegistrationRepository(registration);
    }
}

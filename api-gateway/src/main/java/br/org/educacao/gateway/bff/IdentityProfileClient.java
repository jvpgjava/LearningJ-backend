package br.org.educacao.gateway.bff;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/**
 * Cliente do identity-service usado pelo BFF. O access token do usuário é
 * enviado no servidor (token relay) e nunca chega ao JavaScript. Qualquer
 * falha (identity fora do ar, timeout, 5xx) vira {@code Mono.empty()}:
 * o chamador degrada com honestidade em vez de inventar dados.
 */
@Component
public class IdentityProfileClient {

    private static final Logger log = LoggerFactory.getLogger(IdentityProfileClient.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    public record IdentityProfile(UUID id, String email, String displayName,
                                  List<String> roles) {
    }

    private final WebClient webClient;

    public IdentityProfileClient(WebClient.Builder builder,
                                 @Value("${identity.service-url:${IDENTITY_SERVICE_URL:http://localhost:8081}}")
                                 String baseUrl) {
        this.webClient = builder.baseUrl(baseUrl).build();
    }

    public Mono<IdentityProfile> fetchProfile(String accessToken) {
        return webClient.get().uri("/api/v1/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .bodyToMono(IdentityProfile.class)
                .timeout(TIMEOUT)
                .doOnError(error -> log.warn("falha ao buscar perfil no identity-service: {}",
                        error.toString()))
                .onErrorResume(error -> Mono.empty());
    }

    public Mono<Void> revokeToken(String accessToken) {
        return webClient.post().uri("/api/v1/me/logout")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .toBodilessEntity()
                .timeout(TIMEOUT)
                .then()
                .doOnError(error -> log.warn("falha ao revogar token no identity-service: {}",
                        error.toString()))
                .onErrorResume(error -> Mono.empty());
    }
}

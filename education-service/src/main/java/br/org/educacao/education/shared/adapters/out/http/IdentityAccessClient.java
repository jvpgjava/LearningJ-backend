package br.org.educacao.education.shared.adapters.out.http;

import br.org.educacao.education.shared.application.port.out.AuthorizationPort;
import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Cliente do identity-service (POST /internal/v1/access/check) com o
 * token de serviço compartilhado (X-Service-Token). Qualquer falha —
 * timeout, 4xx/5xx, identity fora do ar — nega o acesso (fail-closed).
 */
@Component
public class IdentityAccessClient implements AuthorizationPort {

    private static final Logger log = LoggerFactory.getLogger(IdentityAccessClient.class);

    public record AccessCheckResponse(boolean allowed, String reason, long revision,
                                      java.time.Instant expiresAt) {
    }

    public record AccessCheckRequest(UUID userId, String action, String scopeType,
                                     UUID scopeId) {
    }

    private final RestClient restClient;
    private final String serviceToken;

    @Autowired
    public IdentityAccessClient(
            @Value("${identity.service-url:${IDENTITY_SERVICE_URL:http://localhost:8081}}")
            String baseUrl,
            @Value("${internal.service-token:${INTERNAL_SERVICE_TOKEN:}}") String serviceToken) {
        this(buildRestClient(baseUrl), serviceToken);
    }

    IdentityAccessClient(RestClient restClient, String serviceToken) {
        this.restClient = restClient;
        this.serviceToken = serviceToken;
    }

    private static RestClient buildRestClient(String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(3));
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    @Override
    public boolean isAllowed(UUID userId, String action, String scopeType, UUID scopeId) {
        if (serviceToken == null || serviceToken.isBlank()) {
            log.warn("INTERNAL_SERVICE_TOKEN não configurado; negando {}", action);
            return false;
        }
        try {
            AccessCheckResponse response = restClient.post()
                    .uri("/internal/v1/access/check")
                    .header("X-Service-Token", serviceToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new AccessCheckRequest(userId, action, scopeType, scopeId))
                    .retrieve()
                    .body(AccessCheckResponse.class);
            return response != null && response.allowed();
        } catch (Exception e) {
            log.warn("falha ao consultar access/check para {}: {}", action, e.toString());
            return false;
        }
    }
}

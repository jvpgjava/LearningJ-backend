package br.org.educacao.ai.generation.adapters.out.http;

import br.org.educacao.ai.generation.application.port.out.EducationImportPort;
import br.org.educacao.ai.shared.domain.exception.UnavailableException;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

@Component
public class EducationImportClient implements EducationImportPort {

    private static final Logger log = LoggerFactory.getLogger(EducationImportClient.class);

    private final RestClient restClient;
    private final String serviceToken;
    private final ObjectMapper mapper = new ObjectMapper();

    @Autowired
    public EducationImportClient(
            @Value("${education.service-url:${EDUCATION_SERVICE_URL:http://localhost:8082}}")
            String baseUrl,
            @Value("${internal.service-token:}") String serviceToken) {
        this(buildRestClient(baseUrl), serviceToken);
    }

    public EducationImportClient(RestClient restClient, String serviceToken) {
        this.restClient = restClient;
        this.serviceToken = serviceToken;
    }

    private static RestClient buildRestClient(String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    @Override
    public UUID importDraft(UUID actorId, UUID generationJobId, String kind, String contentJson,
                            String answerKeyJson) {
        if (serviceToken == null || serviceToken.isBlank()) {
            throw new UnavailableException("education_import_unavailable",
                    "importação indisponível sem token interno");
        }
        try {
            ObjectNode body = mapper.createObjectNode();
            body.put("actorId", actorId.toString());
            body.put("generationJobId", generationJobId.toString());
            body.put("kind", kind);
            body.set("content", mapper.readTree(contentJson));
            if (answerKeyJson != null) {
                body.set("answerKey", mapper.readTree(answerKeyJson));
            }
            String response = restClient.post()
                    .uri("/internal/v1/ai-drafts/import")
                    .header("X-Service-Token", serviceToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(mapper.writeValueAsString(body))
                    .retrieve()
                    .body(String.class);
            JsonNode parsed = mapper.readTree(response);
            return UUID.fromString(parsed.get("importedId").asString());
        } catch (UnavailableException e) {
            throw e;
        } catch (Exception e) {
            log.warn("falha ao importar rascunho no education-service: {}", e.toString());
            throw new UnavailableException("education_import_unavailable",
                    "não foi possível importar o rascunho agora");
        }
    }
}

package br.org.educacao.ai.tutor.adapters.out.http;

import br.org.educacao.ai.shared.domain.exception.ForbiddenException;
import br.org.educacao.ai.shared.domain.exception.UnavailableException;
import br.org.educacao.ai.tutor.application.port.out.KnowledgeRetrievalPort;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class KnowledgeRetrievalClient implements KnowledgeRetrievalPort {

    public record RetrievalRequest(UUID actorId, UUID courseId, UUID lessonId,
                                   UUID organizationId, String query, int topK) {
    }

    public record ChunkResponse(UUID citationId, UUID materialId, int revision, UUID courseId,
                                String locator, String text, double score) {
    }

    public record RetrievalResponse(UUID courseId, List<ChunkResponse> chunks) {
    }

    private final RestClient restClient;
    private final String serviceToken;

    @Autowired
    public KnowledgeRetrievalClient(
            @Value("${knowledge.service-url:${KNOWLEDGE_SERVICE_URL:http://localhost:8084}}")
            String baseUrl,
            @Value("${internal.service-token:${INTERNAL_SERVICE_TOKEN:}}") String serviceToken) {
        this(buildRestClient(baseUrl), serviceToken);
    }

    public KnowledgeRetrievalClient(RestClient restClient, String serviceToken) {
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
    public List<Source> retrieve(UUID actorId, UUID courseId, UUID lessonId, String query,
                                 int topK) {
        if (serviceToken == null || serviceToken.isBlank()) {
            throw new UnavailableException("token de serviço não configurado");
        }
        try {
            RetrievalResponse response = restClient.post()
                    .uri("/internal/v1/retrieval")
                    .header("X-Service-Token", serviceToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new RetrievalRequest(actorId, courseId, lessonId, null, query, topK))
                    .retrieve()
                    .body(RetrievalResponse.class);
            if (response == null || response.chunks() == null) {
                throw new UnavailableException("knowledge-service sem resposta");
            }
            return response.chunks().stream()
                    .map(c -> new Source(c.citationId(), c.materialId(), c.revision(),
                            c.courseId(), c.locator(), c.text(), c.score()))
                    .toList();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.FORBIDDEN) {
                throw new ForbiddenException("sem acesso às fontes deste curso");
            }
            throw new UnavailableException("knowledge-service indisponível");
        } catch (UnavailableException | ForbiddenException e) {
            throw e;
        } catch (Exception e) {
            throw new UnavailableException("knowledge-service indisponível");
        }
    }
}

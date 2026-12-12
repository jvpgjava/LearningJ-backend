package br.org.educacao.knowledge.ingestion.adapters.out.http;

import br.org.educacao.knowledge.ingestion.application.port.out.EducationMaterialPort;
import br.org.educacao.knowledge.shared.domain.exception.NotFoundException;
import br.org.educacao.knowledge.shared.domain.exception.UnavailableException;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class EducationMaterialClient implements EducationMaterialPort {

    private final RestClient restClient;
    private final String serviceToken;

    @Autowired
    public EducationMaterialClient(
            @Value("${education.service-url:${EDUCATION_SERVICE_URL:http://localhost:8082}}")
            String baseUrl,
            @Value("${internal.service-token:${INTERNAL_SERVICE_TOKEN:}}") String serviceToken) {
        this(buildRestClient(baseUrl), serviceToken);
    }

    public EducationMaterialClient(RestClient restClient, String serviceToken) {
        this.restClient = restClient;
        this.serviceToken = serviceToken;
    }

    private static RestClient buildRestClient(String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    @Override
    public MaterialAccess access(UUID materialId) {
        if (serviceToken == null || serviceToken.isBlank()) {
            throw new UnavailableException("token de serviço não configurado");
        }
        try {
            MaterialAccess response = restClient.get()
                    .uri("/internal/v1/materials/{materialId}/access", materialId)
                    .header("X-Service-Token", serviceToken)
                    .retrieve()
                    .body(MaterialAccess.class);
            if (response == null) {
                throw new UnavailableException("education-service sem resposta");
            }
            return response;
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new NotFoundException("material não encontrado");
            }
            throw new UnavailableException("education-service indisponível");
        } catch (UnavailableException | NotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new UnavailableException("education-service indisponível");
        }
    }
}

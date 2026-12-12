package br.org.educacao.knowledge.shared.adapters.out.http;

import br.org.educacao.knowledge.shared.application.port.out.CourseAccessPort;
import br.org.educacao.knowledge.shared.domain.exception.NotFoundException;
import br.org.educacao.knowledge.shared.domain.exception.UnavailableException;
import java.time.Duration;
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
public class EducationCourseAccessClient implements CourseAccessPort {

    public record AccessCheckRequest(UUID userId, UUID lessonId) {
    }

    public record AccessCheckResponse(UUID courseId, boolean allowed, boolean canEdit,
                                      boolean enrolled, String courseStatus, UUID lessonId,
                                      boolean lessonBelongsToCourse) {
    }

    private final RestClient restClient;
    private final String serviceToken;

    @Autowired
    public EducationCourseAccessClient(
            @Value("${education.service-url:${EDUCATION_SERVICE_URL:http://localhost:8082}}")
            String baseUrl,
            @Value("${internal.service-token:${INTERNAL_SERVICE_TOKEN:}}") String serviceToken) {
        this(buildRestClient(baseUrl), serviceToken);
    }

    public EducationCourseAccessClient(RestClient restClient, String serviceToken) {
        this.restClient = restClient;
        this.serviceToken = serviceToken;
    }

    private static RestClient buildRestClient(String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(3));
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    @Override
    public CourseAccess check(UUID userId, UUID courseId, UUID lessonId) {
        if (serviceToken == null || serviceToken.isBlank()) {
            throw new UnavailableException("token de serviço não configurado");
        }
        try {
            AccessCheckResponse response = restClient.post()
                    .uri("/internal/v1/courses/{courseId}/access-check", courseId)
                    .header("X-Service-Token", serviceToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new AccessCheckRequest(userId, lessonId))
                    .retrieve()
                    .body(AccessCheckResponse.class);
            if (response == null) {
                throw new UnavailableException("education-service sem resposta");
            }
            return new CourseAccess(response.allowed(), response.canEdit(),
                    response.enrolled(), response.courseStatus(),
                    response.lessonBelongsToCourse());
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new NotFoundException("curso não encontrado");
            }
            throw new UnavailableException("education-service indisponível");
        } catch (UnavailableException | NotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new UnavailableException("education-service indisponível");
        }
    }
}

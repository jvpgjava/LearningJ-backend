package br.org.educacao.ai.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import br.org.educacao.ai.shared.adapters.out.http.EducationCourseAccessClient;
import br.org.educacao.ai.shared.adapters.out.http.IdentityAccessClient;
import br.org.educacao.ai.shared.domain.exception.ForbiddenException;
import br.org.educacao.ai.shared.domain.exception.UnavailableException;
import br.org.educacao.ai.tutor.adapters.out.http.KnowledgeRetrievalClient;
import br.org.educacao.ai.tutor.adapters.in.messaging.MaterialRevokedListener;
import br.org.educacao.ai.tutor.application.port.in.TutorUseCase;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class AiClientsTest {

    @Test
    void retrievalClientLeFontesAutorizadas() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://knowledge");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        UUID courseId = UUID.randomUUID();
        UUID citationId = UUID.randomUUID();
        server.expect(requestTo("http://knowledge/internal/v1/retrieval"))
                .andExpect(header("X-Service-Token", "token"))
                .andRespond(withSuccess("{\"courseId\":\"" + courseId
                        + "\",\"chunks\":[{\"citationId\":\"" + citationId
                        + "\",\"materialId\":\"" + UUID.randomUUID()
                        + "\",\"revision\":1,\"courseId\":\"" + courseId
                        + "\",\"locator\":\"seção: Um\",\"text\":\"texto\","
                        + "\"score\":0.9}]}", MediaType.APPLICATION_JSON));
        var client = new KnowledgeRetrievalClient(builder.build(), "token");
        var sources = client.retrieve(UUID.randomUUID(), courseId, null, "pergunta", 5);
        assertEquals(1, sources.size());
        assertEquals(citationId, sources.get(0).citationId());
        server.verify();
    }

    @Test
    void retrievalClient403EFalhaFechado() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://knowledge");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://knowledge/internal/v1/retrieval"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));
        var client = new KnowledgeRetrievalClient(builder.build(), "token");
        assertThrows(ForbiddenException.class,
                () -> client.retrieve(UUID.randomUUID(), UUID.randomUUID(), null, "x", 5));
        var semToken = new KnowledgeRetrievalClient(builder.build(), "");
        assertThrows(UnavailableException.class,
                () -> semToken.retrieve(UUID.randomUUID(), UUID.randomUUID(), null, "x", 5));
    }

    @Test
    void courseAccessEIdentityFalhamFechado() {
        UUID courseId = UUID.randomUUID();
        RestClient.Builder builder = RestClient.builder().baseUrl("http://education");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://education/internal/v1/courses/" + courseId
                        + "/access-check"))
                .andRespond(withSuccess("{\"courseId\":\"" + courseId
                        + "\",\"allowed\":true,\"canEdit\":false,\"enrolled\":true,"
                        + "\"courseStatus\":\"PUBLISHED\",\"lessonId\":null,"
                        + "\"lessonBelongsToCourse\":false}", MediaType.APPLICATION_JSON));
        assertTrue(new EducationCourseAccessClient(builder.build(), "token")
                .check(UUID.randomUUID(), courseId, null).allowed());

        RestClient.Builder builder2 = RestClient.builder().baseUrl("http://identity");
        MockRestServiceServer server2 = MockRestServiceServer.bindTo(builder2).build();
        server2.expect(requestTo("http://identity/internal/v1/access/check"))
                .andRespond(withServerError());
        assertFalse(new IdentityAccessClient(builder2.build(), "token")
                .isAllowed(UUID.randomUUID(), "ai:manage", "GLOBAL", null));
    }

    @Test
    void listenerDeRevogacao() {
        TutorUseCase tutor = Mockito.mock(TutorUseCase.class);
        MaterialRevokedListener listener = new MaterialRevokedListener(tutor);
        UUID materialId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        listener.onMaterialRevoked("{\"eventId\":\"" + eventId
                + "\",\"materialId\":\"" + materialId + "\"}");
        Mockito.verify(tutor).receiveMaterialRevoked(eventId, materialId);
        listener.onMaterialRevoked("inválido");
        listener.onMaterialRevoked(null);
        Mockito.verifyNoMoreInteractions(tutor);
    }
}

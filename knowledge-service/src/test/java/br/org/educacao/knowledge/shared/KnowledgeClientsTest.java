package br.org.educacao.knowledge.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import br.org.educacao.knowledge.ingestion.adapters.out.http.EducationMaterialClient;
import br.org.educacao.knowledge.ingestion.adapters.out.storage.HttpMaterialContentAdapter;
import br.org.educacao.knowledge.shared.adapters.out.http.EducationCourseAccessClient;
import br.org.educacao.knowledge.shared.adapters.out.http.IdentityAccessClient;
import br.org.educacao.knowledge.shared.domain.exception.NotFoundException;
import br.org.educacao.knowledge.shared.domain.exception.UnavailableException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class KnowledgeClientsTest {

    @Test
    void materialClientLeContratoInterno() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://education");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        UUID materialId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        server.expect(requestTo("http://education/internal/v1/materials/" + materialId
                        + "/access"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Service-Token", "token"))
                .andRespond(withSuccess("{\"materialId\":\"" + materialId
                        + "\",\"courseId\":\"" + courseId
                        + "\",\"ownerId\":\"" + UUID.randomUUID()
                        + "\",\"status\":\"VALIDATED\",\"indexEligible\":true,"
                        + "\"storageKey\":\"k\",\"checksumSha256\":\"" + "a".repeat(64)
                        + "\",\"fileName\":\"a.md\",\"mimeType\":\"text/markdown\","
                        + "\"sizeBytes\":10,\"license\":null}",
                        MediaType.APPLICATION_JSON));
        var client = new EducationMaterialClient(builder.build(), "token");
        var access = client.access(materialId);
        assertTrue(access.isValidatedAndEligible());
        assertEquals(courseId, access.courseId());
        server.verify();
    }

    @Test
    void materialClientFalhaFechado() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://education");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        UUID materialId = UUID.randomUUID();
        server.expect(requestTo("http://education/internal/v1/materials/" + materialId
                        + "/access"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        var client = new EducationMaterialClient(builder.build(), "token");
        assertThrows(NotFoundException.class, () -> client.access(materialId));
        var semToken = new EducationMaterialClient(builder.build(), "");
        assertThrows(UnavailableException.class, () -> semToken.access(materialId));
    }

    @Test
    void courseAccessClientEFalhaFechado() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://education");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        UUID courseId = UUID.randomUUID();
        server.expect(requestTo("http://education/internal/v1/courses/" + courseId
                        + "/access-check"))
                .andRespond(withSuccess("{\"courseId\":\"" + courseId
                        + "\",\"allowed\":true,\"canEdit\":false,\"enrolled\":true,"
                        + "\"courseStatus\":\"PUBLISHED\",\"lessonId\":null,"
                        + "\"lessonBelongsToCourse\":false}", MediaType.APPLICATION_JSON));
        var client = new EducationCourseAccessClient(builder.build(), "token");
        assertTrue(client.check(UUID.randomUUID(), courseId, null).allowed());

        RestClient.Builder builder2 = RestClient.builder().baseUrl("http://education");
        MockRestServiceServer server2 = MockRestServiceServer.bindTo(builder2).build();
        server2.expect(requestTo("http://education/internal/v1/courses/" + courseId
                        + "/access-check"))
                .andRespond(withServerError());
        var client2 = new EducationCourseAccessClient(builder2.build(), "token");
        assertThrows(UnavailableException.class,
                () -> client2.check(UUID.randomUUID(), courseId, null));
    }

    @Test
    void identityClientNegaEmFalha() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://identity");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://identity/internal/v1/access/check"))
                .andRespond(withServerError());
        var client = new IdentityAccessClient(builder.build(), "token");
        assertFalse(client.isAllowed(UUID.randomUUID(), "ai:manage", "GLOBAL", null));
        assertFalse(new IdentityAccessClient(builder.build(), "")
                .isAllowed(UUID.randomUUID(), "ai:manage", "GLOBAL", null));
    }

    @Test
    void storageAdapterExigeBaseConfiguradaEChaveSegura() {
        var semBase = new HttpMaterialContentAdapter("");
        assertThrows(UnavailableException.class, () -> semBase.fetch("a/b.md", 100));
        var adapter = new HttpMaterialContentAdapter("https://storage.exemplo.com/bucket");
        assertThrows(IllegalArgumentException.class,
                () -> adapter.fetch("../segredo", 100));
        assertThrows(IllegalArgumentException.class,
                () -> adapter.fetch("https://evil.exemplo.com/x", 100));
    }
}

package br.org.educacao.education.shared.adapters.out.http;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * Usa MockRestServiceServer: a sandbox desta VM bloqueia TCP de processos
 * JVM, então nenhum teste abre socket real.
 */
class IdentityAccessClientTest {

    private record Setup(RestClient client, MockRestServiceServer server) {
    }

    private Setup setup() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("http://localhost:8081");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new Setup(builder.build(), server);
    }

    private static final String SUCCESS =
            "{\"allowed\":true,\"reason\":\"ok\",\"revision\":3,\"expiresAt\":null}";

    @Test
    void permitidoQuandoIdentityAutoriza() {
        Setup setup = setup();
        setup.server().expect(requestTo("http://localhost:8081/internal/v1/access/check"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Service-Token", "token-servico"))
                .andRespond(withSuccess(SUCCESS, MediaType.APPLICATION_JSON));
        IdentityAccessClient client = new IdentityAccessClient(setup.client(), "token-servico");
        UUID userId = UUID.randomUUID();
        assertTrue(client.isAllowed(userId, "course:create", "GLOBAL", null));
        setup.server().verify();
    }

    @Test
    void negadoQuandoIdentityRespondeFalso() {
        Setup setup = setup();
        setup.server().expect(requestTo("http://localhost:8081/internal/v1/access/check"))
                .andRespond(withSuccess(
                        "{\"allowed\":false,\"reason\":\"sem grant\",\"revision\":3,"
                                + "\"expiresAt\":null}",
                        MediaType.APPLICATION_JSON));
        IdentityAccessClient client = new IdentityAccessClient(setup.client(), "token-servico");
        assertFalse(client.isAllowed(UUID.randomUUID(), "course:create", "GLOBAL", null));
        setup.server().verify();
    }

    @Test
    void negadoQuandoIdentityFalha() {
        Setup setup = setup();
        setup.server().expect(requestTo("http://localhost:8081/internal/v1/access/check"))
                .andRespond(withServerError());
        IdentityAccessClient client = new IdentityAccessClient(setup.client(), "token-servico");
        assertFalse(client.isAllowed(UUID.randomUUID(), "course:create", "GLOBAL", null));
        setup.server().verify();
    }

    @Test
    void negadoSemTokenDeServico() {
        Setup setup = setup();
        IdentityAccessClient client = new IdentityAccessClient(setup.client(), "");
        assertFalse(client.isAllowed(UUID.randomUUID(), "course:create", "GLOBAL", null));
    }

    @Test
    void corpoDaRequisicaoTemEscopo() {
        Setup setup = setup();
        UUID courseId = UUID.randomUUID();
        setup.server().expect(requestTo("http://localhost:8081/internal/v1/access/check"))
                .andExpect(jsonPath("$.action").value("course:publish"))
                .andExpect(jsonPath("$.scopeType").value("COURSE"))
                .andExpect(jsonPath("$.scopeId").value(courseId.toString()))
                .andRespond(withSuccess(SUCCESS, MediaType.APPLICATION_JSON));
        IdentityAccessClient client = new IdentityAccessClient(setup.client(), "token-servico");
        assertTrue(client.isAllowed(UUID.randomUUID(), "course:publish", "COURSE", courseId));
        setup.server().verify();
    }
}

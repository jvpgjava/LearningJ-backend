package br.org.educacao.gateway.bff;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import br.org.educacao.gateway.bff.IdentityProfileClient.IdentityProfile;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

class IdentityProfileClientTest {

    private IdentityProfileClient clientFor(ExchangeFunction exchangeFunction) {
        return new IdentityProfileClient(WebClient.builder().exchangeFunction(exchangeFunction),
                "http://identity.test");
    }

    @Test
    void fetchProfileRetornaPerfil() {
        UUID id = UUID.randomUUID();
        String body = "{\"id\":\"" + id + "\",\"email\":\"ana@test.local\","
                + "\"displayName\":\"Ana\",\"roles\":[\"TEACHER\"]}";
        IdentityProfileClient client = clientFor(request -> Mono.just(ClientResponse
                .create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, "application/json")
                .body(body).build()));

        IdentityProfile profile = client.fetchProfile("tok").block();

        assertNotNull(profile);
        assertEquals(id, profile.id());
        assertEquals("ana@test.local", profile.email());
        assertEquals("Ana", profile.displayName());
        assertEquals(List.of("TEACHER"), profile.roles());
    }

    @Test
    void fetchProfileComFalhaRetornaVazio() {
        IdentityProfileClient client = clientFor(request -> Mono.just(ClientResponse
                .create(HttpStatus.INTERNAL_SERVER_ERROR).body("").build()));

        assertNull(client.fetchProfile("tok").block());
    }

    @Test
    void revokeTokenPostaLogoutComBearer() {
        AtomicReference<ClientRequest> captured = new AtomicReference<>();
        IdentityProfileClient client = clientFor(request -> {
            captured.set(request);
            return Mono.just(ClientResponse.create(HttpStatus.NO_CONTENT).build());
        });

        assertNull(client.revokeToken("tok-123").block());

        ClientRequest request = captured.get();
        assertNotNull(request);
        assertEquals(HttpMethod.POST, request.method());
        assertEquals("/api/v1/me/logout", request.url().getPath());
        assertEquals("Bearer tok-123",
                request.headers().getFirst(HttpHeaders.AUTHORIZATION));
    }

    @Test
    void revokeTokenComFalhaCompletaVazio() {
        IdentityProfileClient client = clientFor(request -> Mono.just(ClientResponse
                .create(HttpStatus.BAD_GATEWAY).body("").build()));

        assertNull(client.revokeToken("tok").block());
    }
}

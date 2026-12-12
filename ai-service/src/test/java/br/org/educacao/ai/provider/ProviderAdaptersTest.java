package br.org.educacao.ai.provider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import br.org.educacao.ai.provider.adapters.out.ExtractiveFallbackProvider;
import br.org.educacao.ai.provider.adapters.out.HttpProviderAdapter;
import br.org.educacao.ai.provider.application.port.out.ProviderPort;
import br.org.educacao.ai.provider.infrastructure.config.ProviderConfig;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ProviderAdaptersTest {

    private ProviderPort.TokenSink collecting(List<String> tokens) {
        return new ProviderPort.TokenSink() {
            @Override
            public void onToken(String token) {
                tokens.add(token);
            }

            @Override
            public boolean isCancelled() {
                return false;
            }
        };
    }

    private ProviderPort.ProviderRequest request() {
        return new ProviderPort.ProviderRequest("sistema", "pergunta", 256, List.of(), "ASK");
    }

    @Test
    void fallbackExtrativoRotulado() {
        var provider = new ExtractiveFallbackProvider();
        assertTrue(provider.isFallback());
        assertEquals("offline-extractive", provider.providerName());
        List<String> tokens = new ArrayList<>();
        UUID citation = UUID.randomUUID();
        var result = provider.stream(new ProviderPort.ProviderRequest("s", "p", 256,
                List.of(new ProviderPort.SourceText(citation, "seção: Um", "Texto fonte.")),
                "ASK"), collecting(tokens));
        assertTrue(result.fallback());
        assertTrue(String.join("", tokens).contains(citation.toString()));
    }

    @Test
    void httpAdapterMapeiaRespostaEUsage() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://provedor.exemplo");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://provedor.exemplo/chat/completions"))
                .andExpect(header("Authorization", "Bearer chave-secreta"))
                .andRespond(withSuccess("{\"choices\":[{\"message\":{\"content\":"
                        + "\"Resposta do modelo\"}}],\"usage\":{\"prompt_tokens\":12,"
                        + "\"completion_tokens\":5}}", MediaType.APPLICATION_JSON));
        var adapter = new HttpProviderAdapter(builder.build(), "chave-secreta", "modelo-x");
        List<String> tokens = new ArrayList<>();
        var result = adapter.stream(request(), collecting(tokens));
        assertEquals("Resposta do modelo", String.join("", tokens));
        assertEquals(12, result.promptTokens());
        assertFalse(result.fallback());
        server.verify();
    }

    @Test
    void httpAdapterErrosSemVazarSegredo() {
        for (HttpStatus status : List.of(HttpStatus.UNAUTHORIZED,
                HttpStatus.TOO_MANY_REQUESTS, HttpStatus.INTERNAL_SERVER_ERROR)) {
            RestClient.Builder builder = RestClient.builder()
                    .baseUrl("https://provedor.exemplo");
            MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
            server.expect(requestTo("https://provedor.exemplo/chat/completions"))
                    .andRespond(withStatus(status).body("detalhe interno com chave-secreta"));
            var adapter = new HttpProviderAdapter(builder.build(), "chave-secreta", "m");
            var ex = assertThrows(ProviderPort.ProviderException.class,
                    () -> adapter.stream(request(), collecting(new ArrayList<>())));
            assertFalse(ex.getMessage().contains("chave-secreta"));
            assertFalse(ex.getMessage().contains("detalhe interno"));
        }
    }

    @Test
    void httpAdapterValidaAllowlistEHttps() {
        assertThrows(IllegalStateException.class, () -> new HttpProviderAdapter(
                "http://provedor.exemplo", "k", "m", Set.of(), Duration.ofSeconds(10)));
        assertThrows(IllegalStateException.class, () -> new HttpProviderAdapter(
                "https://outro.exemplo", "k", "m", Set.of("provedor.exemplo"),
                Duration.ofSeconds(10)));
        assertThrows(IllegalStateException.class, () -> new HttpProviderAdapter(
                "https://provedor.exemplo", "", "m", Set.of(), Duration.ofSeconds(10)));
        var localhost = new HttpProviderAdapter("http://localhost:9999", "k", "m",
                Set.of("localhost"), Duration.ofSeconds(10));
        assertEquals("m", localhost.modelName());
    }

    @Test
    void httpAdapterTimeoutERespostaInvalida() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://provedor.exemplo");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://provedor.exemplo/chat/completions"))
                .andRespond(withSuccess("nao-json", MediaType.APPLICATION_JSON));
        var adapter = new HttpProviderAdapter(builder.build(), "k", "m");
        var ex = assertThrows(ProviderPort.ProviderException.class,
                () -> adapter.stream(request(), collecting(new ArrayList<>())));
        assertEquals("PROVIDER_UNAVAILABLE", ex.code());

        RestClient.Builder builder2 = RestClient.builder().baseUrl("https://provedor.exemplo");
        MockRestServiceServer server2 = MockRestServiceServer.bindTo(builder2).build();
        server2.expect(requestTo("https://provedor.exemplo/chat/completions"))
                .andRespond(withSuccess("{\"choices\":[{\"message\":{\"content\":\"\"}}]}",
                        MediaType.APPLICATION_JSON));
        var adapter2 = new HttpProviderAdapter(builder2.build(), "k", "m");
        assertThrows(ProviderPort.ProviderException.class,
                () -> adapter2.stream(request(), collecting(new ArrayList<>())));
    }

    @Test
    void fallbackAcoesESemFontes() {
        var provider = new ExtractiveFallbackProvider();
        for (String action : java.util.List.of("EXPLAIN", "SUMMARIZE", "EXAMPLE")) {
            List<String> tokens = new ArrayList<>();
            provider.stream(new ProviderPort.ProviderRequest("s", "p", 256,
                    List.of(new ProviderPort.SourceText(UUID.randomUUID(), "seção: Um",
                            "Texto.")), action), collecting(tokens));
            assertTrue(String.join("", tokens).contains("modo extrativo offline"));
        }
        List<String> tokens = new ArrayList<>();
        provider.stream(new ProviderPort.ProviderRequest("s", "p", 256, List.of(), null),
                collecting(tokens));
        assertTrue(String.join("", tokens).contains("Não encontrei evidência"));
        var http = new ProviderConfig().providerPort("http", "http://localhost:9999",
                "chave", "modelo", "localhost", 30);
        assertFalse(http.isFallback());
        assertEquals("modelo", http.modelName());
    }

    @Test
    void configPadraoEhFallbackRotulado() {
        ProviderConfig config = new ProviderConfig();
        assertTrue(config.providerPort("none", "", "", "", "", 60).isFallback());
        assertThrows(IllegalStateException.class,
                () -> config.providerPort("desconhecido", "", "", "", "", 60));
        assertThrows(IllegalStateException.class,
                () -> config.providerPort("http", "", "", "", "", 60));
    }
}

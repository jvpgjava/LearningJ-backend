package br.org.educacao.ai.provider.adapters.out;

import br.org.educacao.ai.provider.application.port.out.ProviderPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * Adapter HTTP para provedor configurado pelo operador (base URL em
 * allowlist, chave só por ambiente/secret). Fala o formato
 * /chat/completions somente porque o operador o selecionou explicitamente
 * (ai.provider.type=http); nenhum fornecedor é presumido. Erros nunca
 * expõem chave nem corpo da resposta do provedor.
 */
public class HttpProviderAdapter implements ProviderPort {

    private static final Logger log = LoggerFactory.getLogger(HttpProviderAdapter.class);

    private final RestClient restClient;
    private final String apiKey;
    private final String model;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public HttpProviderAdapter(String baseUrl, String apiKey, String model,
                               Set<String> allowedHosts, Duration timeout) {
        this(buildRestClient(baseUrl, allowedHosts, timeout), apiKey, model);
    }

    public HttpProviderAdapter(RestClient restClient, String apiKey, String model) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("AI_PROVIDER_API_KEY não configurada");
        }
        if (model == null || model.isBlank()) {
            throw new IllegalStateException("AI_PROVIDER_MODEL não configurado");
        }
        this.restClient = restClient;
        this.apiKey = apiKey;
        this.model = model;
    }

    static RestClient buildRestClient(String baseUrl, Set<String> allowedHosts,
                                      Duration timeout) {
        URI uri = validateBaseUrl(baseUrl, allowedHosts);
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(timeout);
        return RestClient.builder()
                .baseUrl(uri.toString())
                .requestFactory(factory)
                .build();
    }

    static URI validateBaseUrl(String baseUrl, Set<String> allowedHosts) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("AI_PROVIDER_BASE_URL não configurada");
        }
        URI uri = URI.create(baseUrl.trim());
        String host = uri.getHost();
        if (host == null) {
            throw new IllegalStateException("AI_PROVIDER_BASE_URL inválida");
        }
        boolean localhost = host.equals("localhost") || host.equals("127.0.0.1");
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !localhost) {
            throw new IllegalStateException("AI_PROVIDER_BASE_URL deve ser https");
        }
        if (allowedHosts != null && !allowedHosts.isEmpty()
                && allowedHosts.stream().noneMatch(host::equalsIgnoreCase)) {
            throw new IllegalStateException(
                    "host do provedor fora da allowlist configurada pelo operador");
        }
        if (uri.getUserInfo() != null) {
            throw new IllegalStateException("AI_PROVIDER_BASE_URL não pode conter credenciais");
        }
        return uri;
    }

    @Override
    public String providerName() {
        return "http";
    }

    @Override
    public String modelName() {
        return model;
    }

    @Override
    public boolean isFallback() {
        return false;
    }

    @Override
    public ProviderResult stream(ProviderRequest request, TokenSink sink) {
        Map<String, Object> body = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", request.systemPrompt()),
                        Map.of("role", "user", "content", request.userPrompt())),
                "max_tokens", request.maxOutputTokens(),
                "stream", false);
        String responseBody;
        try {
            responseBody = restClient.post()
                    .uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
        } catch (HttpStatusCodeException e) {
            int status = e.getStatusCode().value();
            log.warn("provedor de IA respondeu {}", status);
            if (status == 401 || status == 403) {
                throw new ProviderException("PROVIDER_UNAUTHORIZED",
                        "provedor de IA recusou as credenciais configuradas");
            }
            if (status == 429) {
                throw new ProviderException("PROVIDER_RATE_LIMITED",
                        "provedor de IA limitou as requisições");
            }
            throw new ProviderException("PROVIDER_UNAVAILABLE",
                    "provedor de IA indisponível");
        } catch (ResourceAccessException e) {
            log.warn("falha de rede/timeout com provedor de IA: {}", e.getClass().getSimpleName());
            throw new ProviderException("PROVIDER_TIMEOUT",
                    "provedor de IA não respondeu no prazo");
        }
        ParsedResponse parsed = parse(responseBody, request);
        for (String chunk : ExtractiveFallbackProvider.chunks(parsed.text())) {
            if (sink.isCancelled()) {
                break;
            }
            sink.onToken(chunk);
        }
        return new ProviderResult(providerName(), model, parsed.promptTokens(),
                parsed.completionTokens(), false);
    }

    private ParsedResponse parse(String responseBody, ProviderRequest request) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (!content.isTextual() || content.asText().isBlank()) {
                throw new ProviderException("PROVIDER_UNAVAILABLE",
                        "provedor de IA retornou resposta vazia");
            }
            JsonNode usage = root.path("usage");
            int promptTokens = usage.path("prompt_tokens").asInt(
                    ExtractiveFallbackProvider.estimateTokens(request.userPrompt()));
            int completionTokens = usage.path("completion_tokens").asInt(
                    ExtractiveFallbackProvider.estimateTokens(content.asText()));
            return new ParsedResponse(content.asText(), promptTokens, completionTokens);
        } catch (ProviderException e) {
            throw e;
        } catch (Exception e) {
            throw new ProviderException("PROVIDER_UNAVAILABLE",
                    "resposta do provedor de IA não pôde ser interpretada");
        }
    }

    private record ParsedResponse(String text, int promptTokens, int completionTokens) {
    }
}

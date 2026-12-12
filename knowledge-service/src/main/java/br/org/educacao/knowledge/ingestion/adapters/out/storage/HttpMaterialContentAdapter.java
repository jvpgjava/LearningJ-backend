package br.org.educacao.knowledge.ingestion.adapters.out.storage;

import br.org.educacao.knowledge.ingestion.application.port.out.MaterialContentPort;
import br.org.educacao.knowledge.shared.domain.exception.UnavailableException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Lê o arquivo somente da base de storage configurada pelo operador
 * (KNOWLEDGE_STORAGE_BASE_URL) + storageKey validada. Sem base
 * configurada, falha fechado. Redirects não são seguidos.
 */
@Component
public class HttpMaterialContentAdapter implements MaterialContentPort {

    private final String storageBaseUrl;
    private final HttpClient httpClient;

    @Autowired
    public HttpMaterialContentAdapter(
            @Value("${knowledge.storage.base-url:${KNOWLEDGE_STORAGE_BASE_URL:}}")
            String storageBaseUrl) {
        this(storageBaseUrl, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build());
    }

    public HttpMaterialContentAdapter(String storageBaseUrl, HttpClient httpClient) {
        this.storageBaseUrl = storageBaseUrl;
        this.httpClient = httpClient;
    }

    @Override
    public byte[] fetch(String storageKey, long maxBytes) {
        URI uri = resolve(storageKey);
        try {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(30))
                    .GET()
                    .build();
            HttpResponse<InputStream> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() != 200) {
                throw new UnavailableException("storage respondeu " + response.statusCode());
            }
            try (InputStream body = response.body()) {
                byte[] bytes = body.readNBytes((int) Math.min(maxBytes + 1, Integer.MAX_VALUE));
                if (bytes.length > maxBytes) {
                    throw new IllegalArgumentException("conteúdo excede o limite de indexação");
                }
                return bytes;
            }
        } catch (UnavailableException | IllegalArgumentException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new UnavailableException("leitura do storage interrompida");
        } catch (Exception e) {
            throw new UnavailableException("storage indisponível");
        }
    }

    URI resolve(String storageKey) {
        if (storageBaseUrl == null || storageBaseUrl.isBlank()) {
            throw new UnavailableException("KNOWLEDGE_STORAGE_BASE_URL não configurado");
        }
        if (storageKey == null || storageKey.isBlank() || storageKey.contains("..")
                || storageKey.startsWith("/") || storageKey.contains("\\")
                || storageKey.contains("://")) {
            throw new IllegalArgumentException("storageKey inválida");
        }
        String base = storageBaseUrl.endsWith("/")
                ? storageBaseUrl.substring(0, storageBaseUrl.length() - 1) : storageBaseUrl;
        URI uri = URI.create(base + "/" + storageKey);
        URI baseUri = URI.create(base);
        if (!uri.getScheme().equals(baseUri.getScheme())
                || !uri.getHost().equals(baseUri.getHost())) {
            throw new IllegalArgumentException("storageKey fora da base configurada");
        }
        return uri;
    }
}

package br.org.educacao.ai.provider.application.port.out;

import java.util.List;
import java.util.UUID;

/**
 * Porta do provedor generativo, independente de fornecedor. A chave vive
 * só no adapter HTTP configurado pelo operador; fallback offline é
 * extrativo, rotulado e nunca apresentado como modelo real.
 */
public interface ProviderPort {

    record SourceText(UUID citationId, String locator, String text) {
    }

    record ProviderRequest(String systemPrompt, String userPrompt, int maxOutputTokens,
                           List<SourceText> sources, String action) {
    }

    record ProviderResult(String provider, String model, int promptTokens,
                          int completionTokens, boolean fallback) {
    }

    interface TokenSink {
        void onToken(String token);

        boolean isCancelled();
    }

    class ProviderException extends RuntimeException {
        private final String code;

        public ProviderException(String code, String message) {
            super(message);
            this.code = code;
        }

        public String code() {
            return code;
        }
    }

    String providerName();

    String modelName();

    boolean isFallback();

    ProviderResult stream(ProviderRequest request, TokenSink sink);
}

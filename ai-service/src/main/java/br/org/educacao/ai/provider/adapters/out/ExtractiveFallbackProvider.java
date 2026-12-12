package br.org.educacao.ai.provider.adapters.out;

import br.org.educacao.ai.provider.application.port.out.ProviderPort;
import java.util.List;

/**
 * Fallback offline claramente rotulado: resposta extrativa montada só dos
 * trechos autorizados recuperados, ou declaração de falta de evidência.
 * Nunca é apresentado como resposta de modelo generativo.
 */
public class ExtractiveFallbackProvider implements ProviderPort {

    public static final String PROVIDER = "offline-extractive";
    public static final String MODEL = "none";
    static final int MAX_EXCERPT_CHARS = 600;

    @Override
    public String providerName() {
        return PROVIDER;
    }

    @Override
    public String modelName() {
        return MODEL;
    }

    @Override
    public boolean isFallback() {
        return true;
    }

    @Override
    public ProviderResult stream(ProviderRequest request, TokenSink sink) {
        String answer = compose(request);
        for (String chunk : chunks(answer)) {
            if (sink.isCancelled()) {
                break;
            }
            sink.onToken(chunk);
        }
        return new ProviderResult(PROVIDER, MODEL, estimateTokens(request.userPrompt()),
                estimateTokens(answer), true);
    }

    static String compose(ProviderRequest request) {
        List<SourceText> sources = request.sources();
        if (sources == null || sources.isEmpty()) {
            return "Não encontrei evidência no material deste curso para responder a isso. "
                    + "Tente reformular a pergunta ou consulte as aulas do curso.";
        }
        StringBuilder builder = new StringBuilder();
        builder.append(switch (request.action() == null ? "ASK" : request.action()) {
            case "SUMMARIZE" -> "Resumo a partir das fontes do curso (modo extrativo offline):\n";
            case "EXPLAIN" -> "Explicação a partir das fontes do curso (modo extrativo offline):\n";
            case "EXAMPLE" -> "Exemplo a partir das fontes do curso (modo extrativo offline):\n";
            default -> "Com base nas fontes do curso (modo extrativo offline):\n";
        });
        for (SourceText source : sources) {
            String excerpt = source.text().trim();
            if (excerpt.length() > MAX_EXCERPT_CHARS) {
                excerpt = excerpt.substring(0, MAX_EXCERPT_CHARS).trim() + "…";
            }
            builder.append("\n- ").append(excerpt)
                    .append(" [").append(source.citationId()).append("] (")
                    .append(source.locator()).append(")\n");
        }
        return builder.toString().trim();
    }

    static List<String> chunks(String text) {
        java.util.List<String> chunks = new java.util.ArrayList<>();
        for (int i = 0; i < text.length(); i += 80) {
            chunks.add(text.substring(i, Math.min(i + 80, text.length())));
        }
        return chunks;
    }

    static int estimateTokens(String text) {
        return text == null ? 0 : Math.max(1, text.length() / 4);
    }
}

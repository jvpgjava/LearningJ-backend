package br.org.educacao.education.catalog.domain.model;

import java.util.regex.Pattern;

/**
 * Sanitização server-side de conteúdo de aula (Markdown/HTML): remove
 * elementos capazes de executar código e atributos de evento, sem depender
 * de biblioteca externa. Não é um sanitizador HTML completo: o conteúdo é
 * tratado como texto/Markdown e renderizado com escape no cliente.
 */
public final class ContentSanitizer {

    private static final Pattern SCRIPT_OR_STYLE_BLOCK = Pattern.compile(
            "<\\s*(script|style)[^>]*>.*?</\\s*\\1\\s*>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern DANGEROUS_TAG = Pattern.compile(
            "<\\s*/?\\s*(script|iframe|object|embed|form|style|link|meta|base|svg|math)[^>]*>",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern EVENT_ATTR = Pattern.compile(
            "\\s+on\\w+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern JAVASCRIPT_HREF = Pattern.compile(
            "(href|src|xlink:href)\\s*=\\s*(\"|')\\s*javascript:",
            Pattern.CASE_INSENSITIVE);

    public String sanitize(String raw) {
        if (raw == null) {
            return "";
        }
        String cleaned = SCRIPT_OR_STYLE_BLOCK.matcher(raw).replaceAll("");
        cleaned = DANGEROUS_TAG.matcher(cleaned).replaceAll("");
        cleaned = EVENT_ATTR.matcher(cleaned).replaceAll("");
        cleaned = JAVASCRIPT_HREF.matcher(cleaned).replaceAll("$1=$2#:");
        return cleaned;
    }
}

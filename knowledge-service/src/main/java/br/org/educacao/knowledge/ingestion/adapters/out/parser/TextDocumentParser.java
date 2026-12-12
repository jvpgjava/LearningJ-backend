package br.org.educacao.knowledge.ingestion.adapters.out.parser;

import br.org.educacao.knowledge.ingestion.application.port.out.DocumentParserPort;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Parser restrito TXT/Markdown (formatos com suporte comprovado offline).
 * PDF/DOCX/PPTX exigem biblioteca de parser ainda não presente no build:
 * são rejeitados como UNSUPPORTED_FORMAT, nunca fingidos como indexados.
 * Conteúdo ativo nunca é executado; binário/corrompido é rejeitado.
 */
@Component
public class TextDocumentParser implements DocumentParserPort {

    static final int MAX_CHARS = 2_000_000;
    private static final Set<String> MIME_TYPES = Set.of(
            "text/plain", "text/markdown", "text/x-markdown");

    @Override
    public List<ParsedSection> parse(byte[] content, String mimeType, String fileName) {
        if (!isSupported(mimeType, fileName)) {
            throw new UnsupportedFormatException("formato não suportado para indexação: "
                    + mimeType);
        }
        String text = decode(content);
        if (text.length() > MAX_CHARS) {
            throw new CorruptFileException("documento excede o limite de caracteres");
        }
        long control = text.chars()
                .filter(c -> c < 0x20 && c != '\n' && c != '\r' && c != '\t').count();
        if (control > 0) {
            throw new CorruptFileException("conteúdo binário ou corrompido");
        }
        return sections(text, isMarkdown(mimeType, fileName));
    }

    static boolean isSupported(String mimeType, String fileName) {
        if (mimeType != null && MIME_TYPES.contains(mimeType.toLowerCase(Locale.ROOT))) {
            return true;
        }
        String name = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        return name.endsWith(".txt") || name.endsWith(".md") || name.endsWith(".markdown");
    }

    private static boolean isMarkdown(String mimeType, String fileName) {
        String name = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        return (mimeType != null && mimeType.contains("markdown"))
                || name.endsWith(".md") || name.endsWith(".markdown");
    }

    private static String decode(byte[] content) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content)).toString();
        } catch (CharacterCodingException e) {
            throw new CorruptFileException("arquivo não é UTF-8 válido");
        }
    }

    private static List<ParsedSection> sections(String text, boolean markdown) {
        List<ParsedSection> sections = new ArrayList<>();
        String[] lines = text.split("\r?\n", -1);
        String locator = markdown ? "seção: início" : null;
        int sectionStartLine = 1;
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (markdown && line.matches("#{1,6} .+")) {
                flush(sections, locator, sectionStartLine, i, current, markdown);
                locator = "seção: " + line.replaceFirst("#{1,6} ", "").trim();
                sectionStartLine = i + 1;
                current = new StringBuilder();
                continue;
            }
            current.append(line).append('\n');
        }
        flush(sections, locator, sectionStartLine, lines.length, current, markdown);
        return sections;
    }

    private static void flush(List<ParsedSection> sections, String locator, int startLine,
                              int endLine, StringBuilder current, boolean markdown) {
        String text = current.toString().trim();
        if (text.isBlank()) {
            return;
        }
        String effective = markdown ? locator : "linhas " + startLine + "-" + endLine;
        sections.add(new ParsedSection(effective, text));
    }
}

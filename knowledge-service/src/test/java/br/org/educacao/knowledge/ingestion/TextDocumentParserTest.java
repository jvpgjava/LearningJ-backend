package br.org.educacao.knowledge.ingestion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.knowledge.ingestion.adapters.out.parser.TextDocumentParser;
import br.org.educacao.knowledge.ingestion.application.port.out.DocumentParserPort;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class TextDocumentParserTest {

    private final TextDocumentParser parser = new TextDocumentParser();

    @Test
    void markdownComSecoesRastreaveis() {
        var sections = parser.parse("# Um\nTexto um.\n## Dois\nTexto dois."
                .getBytes(StandardCharsets.UTF_8), "text/markdown", "a.md");
        assertEquals(2, sections.size());
        assertEquals("seção: Um", sections.get(0).locator());
        assertEquals("seção: Dois", sections.get(1).locator());
    }

    @Test
    void textoPuroComLinhas() {
        var sections = parser.parse("linha um\nlinha dois"
                .getBytes(StandardCharsets.UTF_8), "text/plain", "a.txt");
        assertEquals(1, sections.size());
        assertTrue(sections.get(0).locator().startsWith("linhas "));
    }

    @Test
    void pdfNaoEhFingidoComoSuportado() {
        assertThrows(DocumentParserPort.UnsupportedFormatException.class,
                () -> parser.parse("%PDF-1.7".getBytes(StandardCharsets.UTF_8),
                        "application/pdf", "a.pdf"));
        assertThrows(DocumentParserPort.UnsupportedFormatException.class,
                () -> parser.parse(new byte[] {1, 2}, "application/zip", "a.docx"));
    }

    @Test
    void binarioCorrompidoEhRejeitado() {
        assertThrows(DocumentParserPort.CorruptFileException.class,
                () -> parser.parse(new byte[] {(byte) 0xff, (byte) 0xfe, 0x00},
                        "text/plain", "a.txt"));
        assertThrows(DocumentParserPort.CorruptFileException.class,
                () -> parser.parse("texto\u0000binario".getBytes(StandardCharsets.UTF_8),
                        "text/plain", "a.txt"));
    }
}

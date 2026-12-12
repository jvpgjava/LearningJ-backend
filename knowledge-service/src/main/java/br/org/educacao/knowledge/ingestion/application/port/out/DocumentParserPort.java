package br.org.educacao.knowledge.ingestion.application.port.out;

import java.util.List;

/** Parser restrito: extrai seções com locator rastreável ou rejeita. */
public interface DocumentParserPort {

    record ParsedSection(String locator, String text) {
    }

    class UnsupportedFormatException extends RuntimeException {
        public UnsupportedFormatException(String message) {
            super(message);
        }
    }

    class CorruptFileException extends RuntimeException {
        public CorruptFileException(String message) {
            super(message);
        }
    }

    List<ParsedSection> parse(byte[] content, String mimeType, String fileName);
}

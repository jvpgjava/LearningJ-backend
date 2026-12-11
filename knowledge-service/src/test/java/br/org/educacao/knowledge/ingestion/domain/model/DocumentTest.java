package br.org.educacao.knowledge.ingestion.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class DocumentTest {

    @Test
    void documentoValidoECriado() {
        Document document = new Document(UUID.randomUUID(), 1, "abc123", DocumentState.RECEIVED);
        assertEquals(DocumentState.RECEIVED, document.state());
    }

    @Test
    void revisaoZeroERejeitada() {
        assertThrows(IllegalArgumentException.class, () ->
                new Document(UUID.randomUUID(), 0, "abc123", DocumentState.RECEIVED));
    }

    @Test
    void checksumEmBrancoERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new Document(UUID.randomUUID(), 1, " ", DocumentState.RECEIVED));
    }

    @Test
    void checksumNuloERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new Document(UUID.randomUUID(), 1, null, DocumentState.RECEIVED));
    }
}

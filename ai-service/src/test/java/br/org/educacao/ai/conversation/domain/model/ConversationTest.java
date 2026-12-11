package br.org.educacao.ai.conversation.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ConversationTest {

    @Test
    void conversaValidaECriada() {
        Conversation conversation = new Conversation(UUID.randomUUID(), UUID.randomUUID(), "course:123", ConversationStatus.ACTIVE);
        assertEquals(ConversationStatus.ACTIVE, conversation.status());
    }

    @Test
    void escopoEmBrancoERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new Conversation(UUID.randomUUID(), UUID.randomUUID(), " ", ConversationStatus.ACTIVE));
    }

    @Test
    void escopoLongoERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new Conversation(UUID.randomUUID(), UUID.randomUUID(), "x".repeat(129), ConversationStatus.ACTIVE));
    }

    @Test
    void escopoNuloERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new Conversation(UUID.randomUUID(), UUID.randomUUID(), null, ConversationStatus.ACTIVE));
    }
}

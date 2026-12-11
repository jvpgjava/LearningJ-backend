package br.org.educacao.community.social.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class PostTest {

    @Test
    void postValidoECriado() {
        Post post = new Post(UUID.randomUUID(), UUID.randomUUID(), "Olá", Visibility.PUBLIC, PostStatus.PUBLISHED);
        assertEquals(Visibility.PUBLIC, post.visibility());
    }

    @Test
    void conteudoEmBrancoERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new Post(UUID.randomUUID(), UUID.randomUUID(), " ", Visibility.PUBLIC, PostStatus.DRAFT));
    }

    @Test
    void conteudoLongoERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new Post(UUID.randomUUID(), UUID.randomUUID(), "x".repeat(5001), Visibility.PUBLIC, PostStatus.DRAFT));
    }

    @Test
    void conteudoNuloERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new Post(UUID.randomUUID(), UUID.randomUUID(), null, Visibility.PUBLIC, PostStatus.DRAFT));
    }
}

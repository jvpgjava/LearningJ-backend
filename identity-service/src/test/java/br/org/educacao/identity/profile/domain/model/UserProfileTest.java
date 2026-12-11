package br.org.educacao.identity.profile.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserProfileTest {

    @Test
    void perfilValidoECriado() {
        UserProfile profile = new UserProfile(UUID.randomUUID(), "https://idp.exemplo.test", "sub-1", "João", ProfileStatus.ACTIVE);
        assertEquals(ProfileStatus.ACTIVE, profile.status());
    }

    @Test
    void subjectEmBrancoERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new UserProfile(UUID.randomUUID(), "https://idp.exemplo.test", " ", "João", ProfileStatus.ACTIVE));
    }

    @Test
    void displayNameLongoERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new UserProfile(UUID.randomUUID(), "https://idp.exemplo.test", "sub-1", "x".repeat(121), ProfileStatus.ACTIVE));
    }

    @Test
    void issuerEmBrancoERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new UserProfile(UUID.randomUUID(), " ", "sub-1", "João", ProfileStatus.ACTIVE));
    }

    @Test
    void subjectNuloERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                new UserProfile(UUID.randomUUID(), "https://idp.exemplo.test", null, "João", ProfileStatus.ACTIVE));
    }

    @Test
    void displayNameNuloEValido() {
        UserProfile profile = new UserProfile(UUID.randomUUID(), "https://idp.exemplo.test", "sub-1", null, ProfileStatus.ACTIVE);
        assertEquals(ProfileStatus.ACTIVE, profile.status());
    }
}

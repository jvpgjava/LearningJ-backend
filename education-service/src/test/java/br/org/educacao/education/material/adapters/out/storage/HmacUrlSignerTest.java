package br.org.educacao.education.material.adapters.out.storage;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class HmacUrlSignerTest {

    private final HmacUrlSigner signer =
            new HmacUrlSigner("http://localhost:9000/learningj", "segredo-de-teste");

    @Test
    void tokenValidoVerifica() {
        String token = signer.signDownload("material-1", Instant.now().plusSeconds(60));
        assertTrue(signer.verifyDownload("material-1", token));
    }

    @Test
    void tokenExpiradoNaoVerifica() {
        String token = signer.signDownload("material-1", Instant.now().minusSeconds(10));
        assertFalse(signer.verifyDownload("material-1", token));
    }

    @Test
    void tokenDeOutroMaterialNaoVerifica() {
        String token = signer.signDownload("material-1", Instant.now().plusSeconds(60));
        assertFalse(signer.verifyDownload("material-2", token));
    }

    @Test
    void tokenAdulteradoNaoVerifica() {
        String token = signer.signDownload("material-1", Instant.now().plusSeconds(60));
        assertFalse(signer.verifyDownload("material-1", token + "x"));
        assertFalse(signer.verifyDownload("material-1", "lixo"));
        assertFalse(signer.verifyDownload("material-1", null));
    }

    @Test
    void semSegredoNaoAssina() {
        HmacUrlSigner semSegredo = new HmacUrlSigner("http://localhost:9000/learningj", "");
        assertThrows(IllegalStateException.class,
                () -> semSegredo.signDownload("m", Instant.now().plusSeconds(60)));
        assertFalse(semSegredo.verifyDownload("m", "1.abc"));
    }

    @Test
    void semStorageNaoGeraUrl() {
        HmacUrlSigner semStorage = new HmacUrlSigner("", "segredo-de-teste");
        assertThrows(IllegalStateException.class, () -> semStorage.storageUrl("k"));
    }
}

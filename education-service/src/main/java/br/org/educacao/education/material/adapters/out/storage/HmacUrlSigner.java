package br.org.educacao.education.material.adapters.out.storage;

import br.org.educacao.education.material.application.port.out.UrlSigningPort;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Assinatura HMAC-SHA256 de URLs de curta duração. O token carrega
 * propósito, sujeito e expiração (epoch); a verificação recalcula o MAC
 * e compara em tempo constante. Sem segredo configurado, nenhuma URL
 * assinada é emitida (fail-closed).
 */
@Component
public class HmacUrlSigner implements UrlSigningPort {

    private final String storageBaseUrl;
    private final String secret;

    public HmacUrlSigner(
            @Value("${education.storage.base-url:${EDUCATION_STORAGE_BASE_URL:}}")
            String storageBaseUrl,
            @Value("${education.url-signing-secret:${EDUCATION_URL_SIGNING_SECRET:}}")
            String secret) {
        this.storageBaseUrl = storageBaseUrl == null ? "" : storageBaseUrl.replaceAll("/+$", "");
        this.secret = secret;
    }

    @Override
    public String signUpload(String storageKey, Instant expiresAt) {
        return sign("upload", storageKey, expiresAt);
    }

    @Override
    public String signDownload(String materialId, Instant expiresAt) {
        return sign("download", materialId, expiresAt);
    }

    @Override
    public boolean verifyDownload(String materialId, String token) {
        if (token == null || secret == null || secret.isBlank()) {
            return false;
        }
        String[] parts = token.split("\\.", 2);
        if (parts.length != 2) {
            return false;
        }
        long expiresAt;
        try {
            expiresAt = Long.parseLong(parts[0]);
        } catch (NumberFormatException e) {
            return false;
        }
        if (Instant.ofEpochSecond(expiresAt).isBefore(Instant.now())) {
            return false;
        }
        String expected = sign("download", materialId, Instant.ofEpochSecond(expiresAt));
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                token.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public String storageUrl(String storageKey) {
        if (storageBaseUrl.isBlank()) {
            throw new IllegalStateException("storage não configurado");
        }
        return storageBaseUrl + "/" + storageKey;
    }

    private String sign(String purpose, String subject, Instant expiresAt) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("segredo de assinatura de URL não configurado");
        }
        long epoch = expiresAt.getEpochSecond();
        String payload = purpose + "|" + subject + "|" + epoch;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String hex = HexFormat.of().formatHex(
                    mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
            return epoch + "." + hex;
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("falha ao assinar URL", e);
        }
    }
}

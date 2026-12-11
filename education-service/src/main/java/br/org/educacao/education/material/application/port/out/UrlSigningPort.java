package br.org.educacao.education.material.application.port.out;

import java.time.Instant;

/**
 * Assinatura HMAC de URLs de curta duração (upload direto ao storage e
 * download autorizado). O segredo vem do ambiente e nunca vai ao Git.
 */
public interface UrlSigningPort {

    String signUpload(String storageKey, Instant expiresAt);

    String signDownload(String materialId, Instant expiresAt);

    boolean verifyDownload(String materialId, String token);

    String storageUrl(String storageKey);
}

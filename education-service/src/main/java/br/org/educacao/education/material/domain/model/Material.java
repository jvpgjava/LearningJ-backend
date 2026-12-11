package br.org.educacao.education.material.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Metadados de um arquivo. O conteúdo fica no storage privado; aqui só
 * vivem metadados, checksum e estado de validação. Arquivo em quarentena
 * nunca é servido.
 */
public record Material(UUID id, UUID courseId, UUID ownerId, String fileName, String storageKey,
                       String checksumSha256, long sizeBytes, String mimeType, String license,
                       boolean indexEligible, MaterialStatus status, Instant createdAt) {

    public static final long MAX_SIZE_BYTES = 512L * 1024 * 1024;

    private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern MIME = Pattern.compile("[a-z0-9!#$&^_.+-]+/[a-z0-9!#$&^_.+-]+");

    public Material {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        if (fileName == null || fileName.isBlank() || fileName.length() > 255
                || fileName.contains("/") || fileName.contains("\\") || fileName.contains("..")) {
            throw new IllegalArgumentException("fileName inválido");
        }
        if (storageKey == null || storageKey.isBlank() || storageKey.length() > 500
                || storageKey.contains("..")) {
            throw new IllegalArgumentException("storageKey inválido");
        }
        if (checksumSha256 != null && !SHA256.matcher(checksumSha256).matches()) {
            throw new IllegalArgumentException("checksumSha256 deve ser SHA-256 hexadecimal");
        }
        if (sizeBytes < 1 || sizeBytes > MAX_SIZE_BYTES) {
            throw new IllegalArgumentException("sizeBytes entre 1 e 512 MiB");
        }
        if (mimeType == null || !MIME.matcher(mimeType).matches()) {
            throw new IllegalArgumentException("mimeType inválido");
        }
        if (license != null && license.length() > 200) {
            throw new IllegalArgumentException("license com no máximo 200 caracteres");
        }
    }

    public static String sanitizeFileName(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("fileName obrigatório");
        }
        String base = raw.replace('\\', '/');
        int slash = base.lastIndexOf('/');
        if (slash >= 0) {
            base = base.substring(slash + 1);
        }
        base = base.trim();
        if (base.isBlank() || base.equals(".") || base.equals("..") || base.contains("..")) {
            throw new IllegalArgumentException("fileName inválido");
        }
        return base;
    }
}

package br.org.educacao.identity.invitation.domain.model;

import br.org.educacao.identity.shared.domain.exception.ConflictException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

/**
 * Convite de uso único com expiração. O token em claro só existe na resposta
 * de criação; persistido fica apenas o hash SHA-256.
 */
public record Invitation(UUID id, UUID organizationId, String invitedRole, String tokenHash,
                         Instant expiresAt, Instant acceptedAt, Instant revokedAt, UUID createdBy) {

    public Invitation {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(organizationId, "organizationId");
        if (invitedRole == null || invitedRole.isBlank()) {
            throw new IllegalArgumentException("invitedRole obrigatório");
        }
        if (tokenHash == null || tokenHash.length() != 64) {
            throw new IllegalArgumentException("tokenHash SHA-256 obrigatório");
        }
        Objects.requireNonNull(expiresAt, "expiresAt");
        Objects.requireNonNull(createdBy, "createdBy");
    }

    public static String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    public static boolean matchesToken(String token, String tokenHash) {
        byte[] expected = HexFormat.of().parseHex(tokenHash);
        byte[] actual;
        try {
            actual = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
        return MessageDigest.isEqual(expected, actual);
    }

    public boolean isUsableAt(Instant now) {
        return acceptedAt == null && revokedAt == null && now.isBefore(expiresAt);
    }

    public Invitation accept(Instant now) {
        if (!isUsableAt(now)) {
            throw new ConflictException("convite inválido, expirado ou já utilizado");
        }
        return new Invitation(id, organizationId, invitedRole, tokenHash,
                expiresAt, now, revokedAt, createdBy);
    }

    public Invitation revoke(Instant now) {
        if (acceptedAt != null) {
            throw new ConflictException("convite já aceito não pode ser revogado");
        }
        return new Invitation(id, organizationId, invitedRole, tokenHash,
                expiresAt, acceptedAt, now, createdBy);
    }
}

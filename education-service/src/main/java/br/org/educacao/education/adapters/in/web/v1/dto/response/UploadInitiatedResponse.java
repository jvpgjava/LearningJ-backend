package br.org.educacao.education.adapters.in.web.v1.dto.response;

import java.time.Instant;
import java.util.UUID;

public record UploadInitiatedResponse(UUID materialId, String storageKey, String uploadUrl,
                                      Instant expiresAt) {
}

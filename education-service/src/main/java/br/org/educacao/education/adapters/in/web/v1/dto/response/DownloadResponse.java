package br.org.educacao.education.adapters.in.web.v1.dto.response;

import java.time.Instant;

public record DownloadResponse(String downloadUrl, Instant expiresAt) {
}

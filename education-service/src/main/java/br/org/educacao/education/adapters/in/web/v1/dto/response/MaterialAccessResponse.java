package br.org.educacao.education.adapters.in.web.v1.dto.response;

import java.util.UUID;

public record MaterialAccessResponse(UUID materialId, String status, boolean indexEligible,
                                     String storageKey, String checksumSha256) {
}

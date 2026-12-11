package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CompleteUploadRequest(
        @NotBlank @Pattern(regexp = "[0-9a-f]{64}") String checksumSha256,
        @Min(1) long sizeBytes) {
}

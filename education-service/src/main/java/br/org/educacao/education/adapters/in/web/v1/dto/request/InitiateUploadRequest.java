package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record InitiateUploadRequest(
        @NotNull UUID courseId,
        @NotBlank @Size(max = 255) String fileName,
        @Min(1) long sizeBytes,
        @NotBlank String mimeType,
        @Pattern(regexp = "[0-9a-f]{64}") String checksumSha256,
        @Size(max = 200) String license,
        Boolean indexEligible) {
}

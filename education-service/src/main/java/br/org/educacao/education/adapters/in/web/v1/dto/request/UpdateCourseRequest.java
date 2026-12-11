package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record UpdateCourseRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 2000) String description,
        String level,
        @Min(1) @Max(10000) Integer workloadHours,
        @Size(max = 500) String coverUrl,
        String categorySlug,
        List<String> tagSlugs,
        List<@Size(max = 500) String> objectives,
        List<UUID> prerequisiteIds,
        @NotNull @Min(1) Integer expectedVersion) {
}

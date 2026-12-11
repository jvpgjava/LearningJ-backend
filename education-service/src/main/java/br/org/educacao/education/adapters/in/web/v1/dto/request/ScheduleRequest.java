package br.org.educacao.education.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record ScheduleRequest(
        @NotNull Instant publishAt) {
}

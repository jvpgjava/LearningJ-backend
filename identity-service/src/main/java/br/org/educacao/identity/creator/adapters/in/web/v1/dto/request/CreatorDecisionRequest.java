package br.org.educacao.identity.creator.adapters.in.web.v1.dto.request;

import br.org.educacao.identity.creator.domain.model.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record CreatorDecisionRequest(@NotNull ApplicationStatus decision) {
}

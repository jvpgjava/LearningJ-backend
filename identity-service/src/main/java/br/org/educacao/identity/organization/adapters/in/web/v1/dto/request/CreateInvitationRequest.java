package br.org.educacao.identity.organization.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.NotBlank;

public record CreateInvitationRequest(@NotBlank String invitedRole) {
}

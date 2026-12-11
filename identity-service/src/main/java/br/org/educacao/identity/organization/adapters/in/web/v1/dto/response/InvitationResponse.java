package br.org.educacao.identity.organization.adapters.in.web.v1.dto.response;

import java.time.Instant;
import java.util.UUID;

public record InvitationResponse(UUID id, UUID organizationId, String invitedRole,
                                 Instant expiresAt, String token) {
}

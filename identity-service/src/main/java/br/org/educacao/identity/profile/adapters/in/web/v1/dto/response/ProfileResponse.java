package br.org.educacao.identity.profile.adapters.in.web.v1.dto.response;

import br.org.educacao.identity.profile.domain.model.UserProfile;
import java.util.UUID;

public record ProfileResponse(UUID id, String issuer, String subject, String displayName,
                              String status, long accessRevision) {

    public static ProfileResponse from(UserProfile profile) {
        return new ProfileResponse(profile.id(), profile.issuer(), profile.subject(),
                profile.displayName(), profile.status().name(), profile.accessRevision());
    }
}

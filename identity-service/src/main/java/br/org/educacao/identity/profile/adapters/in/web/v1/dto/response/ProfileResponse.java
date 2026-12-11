package br.org.educacao.identity.profile.adapters.in.web.v1.dto.response;

import br.org.educacao.identity.profile.domain.model.UserProfile;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProfileResponse(UUID id, String issuer, String subject, String displayName,
                              String status, long accessRevision, String email,
                              List<String> roles) {

    public ProfileResponse(UUID id, String issuer, String subject, String displayName,
                           String status, long accessRevision) {
        this(id, issuer, subject, displayName, status, accessRevision, null, List.of());
    }

    public static ProfileResponse from(UserProfile profile) {
        return new ProfileResponse(profile.id(), profile.issuer(), profile.subject(),
                profile.displayName(), profile.status().name(), profile.accessRevision());
    }

    /**
     * Perfil com dados de identidade: {@code email} vem do claim
     * {@code email} do JWT (omitido quando o IdP não o fornece) e
     * {@code roles} são os roleCodes dos grants ativos do usuário
     * (globais e escopados, sem distinção de escopo neste campo;
     * o detalhe por escopo está em GET /api/v1/me/permissions).
     */
    public static ProfileResponse from(UserProfile profile, String email, List<String> roles) {
        return new ProfileResponse(profile.id(), profile.issuer(), profile.subject(),
                profile.displayName(), profile.status().name(), profile.accessRevision(),
                email, roles == null ? List.of() : List.copyOf(roles));
    }
}

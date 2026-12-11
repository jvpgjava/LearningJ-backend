package br.org.educacao.identity.shared.adapters.in.web;

import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.infrastructure.web.ProfileGateFilter;
import jakarta.servlet.http.HttpServletRequest;

public final class CurrentActor {

    private CurrentActor() {
    }

    public static UserProfile requireProfile(HttpServletRequest request) {
        Object profile = request.getAttribute(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE);
        if (profile instanceof UserProfile userProfile) {
            return userProfile;
        }
        throw new IllegalStateException("perfil do ator não resolvido");
    }
}

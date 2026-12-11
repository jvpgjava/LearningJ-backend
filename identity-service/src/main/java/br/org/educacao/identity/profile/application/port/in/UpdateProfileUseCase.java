package br.org.educacao.identity.profile.application.port.in;

import br.org.educacao.identity.profile.domain.model.UserProfile;
import java.util.UUID;

public interface UpdateProfileUseCase {

    UserProfile update(UUID userId, String displayName);
}

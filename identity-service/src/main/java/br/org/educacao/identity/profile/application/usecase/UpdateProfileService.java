package br.org.educacao.identity.profile.application.usecase;

import br.org.educacao.identity.profile.application.port.in.UpdateProfileUseCase;
import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.domain.exception.AccountSuspendedException;
import br.org.educacao.identity.shared.domain.exception.NotFoundException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UpdateProfileService implements UpdateProfileUseCase {

    private final UserProfileRepository profiles;

    public UpdateProfileService(UserProfileRepository profiles) {
        this.profiles = profiles;
    }

    @Override
    @Transactional
    public UserProfile update(UUID userId, String displayName) {
        UserProfile profile = profiles.findById(userId)
                .orElseThrow(() -> new NotFoundException("perfil não encontrado"));
        if (profile.isBlocked()) {
            throw new AccountSuspendedException();
        }
        if (displayName == null || displayName.isBlank() || displayName.length() > 120) {
            throw new IllegalArgumentException("displayName inválido");
        }
        return profiles.save(profile.rename(displayName));
    }
}

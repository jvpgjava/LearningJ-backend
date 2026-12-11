package br.org.educacao.identity.profile.application.port.in;

import br.org.educacao.identity.profile.domain.model.UserProfile;

public interface SyncProfileUseCase {

    UserProfile sync(String issuer, String subject, String displayName);
}

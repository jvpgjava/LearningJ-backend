package br.org.educacao.identity.profile.application.port.out;

import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.application.port.out.PageResult;
import java.util.Optional;
import java.util.UUID;

public interface UserProfileRepository {

    Optional<UserProfile> findByIssuerAndSubject(String issuer, String subject);

    Optional<UserProfile> findById(UUID id);

    UserProfile save(UserProfile profile);

    void incrementAccessRevision(UUID userId);

    PageResult<UserProfile> findPage(String status, int page, int size, String sort);
}

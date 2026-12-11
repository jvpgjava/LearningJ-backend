package br.org.educacao.identity.creator.application.port.out;

import br.org.educacao.identity.creator.domain.model.CreatorApplication;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CreatorApplicationRepository {

    Optional<CreatorApplication> findById(UUID id);

    Optional<CreatorApplication> findPendingByUserAndRole(UUID userId, String requestedRole);

    List<CreatorApplication> findPending(int page, int size);

    List<CreatorApplication> findByUserId(UUID userId);

    CreatorApplication save(CreatorApplication application);
}

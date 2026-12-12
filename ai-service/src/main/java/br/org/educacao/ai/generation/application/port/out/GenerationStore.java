package br.org.educacao.ai.generation.application.port.out;

import br.org.educacao.ai.generation.domain.model.GenerationJob;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GenerationStore {

    void save(GenerationJob job);

    void update(GenerationJob job);

    Optional<GenerationJob> findById(UUID id);

    Optional<GenerationJob> findByIdempotency(UUID ownerId, String idempotencyKey);

    List<GenerationJob> listByOwner(UUID ownerId, int limit);
}

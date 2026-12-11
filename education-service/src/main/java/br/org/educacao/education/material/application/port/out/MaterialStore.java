package br.org.educacao.education.material.application.port.out;

import br.org.educacao.education.material.domain.model.Material;
import br.org.educacao.education.material.domain.model.MaterialStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MaterialStore {

    void saveMaterial(Material material);

    Optional<Material> findMaterialById(UUID id);

    Optional<Material> findMaterialByStorageKey(String storageKey);

    List<Material> listMaterialsByCourse(UUID courseId);

    boolean updateMaterialStatus(UUID id, MaterialStatus status, MaterialStatus expected);

    void updateMaterialMetadata(UUID id, String license, boolean indexEligible);

    void saveUploadSession(UUID materialId, String storageKey, Instant expiresAt);

    Optional<Instant> findUploadSessionExpiry(UUID materialId);
}

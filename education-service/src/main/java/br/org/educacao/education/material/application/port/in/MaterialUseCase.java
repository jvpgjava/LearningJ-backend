package br.org.educacao.education.material.application.port.in;

import br.org.educacao.education.material.domain.model.Material;
import br.org.educacao.education.material.domain.model.MaterialStatus;
import java.util.List;
import java.util.UUID;

public interface MaterialUseCase {

    record InitiateUploadCommand(UUID courseId, String fileName, long sizeBytes, String mimeType,
                                 String checksumSha256, String license, boolean indexEligible) {
    }

    record UploadInitiated(Material material, String uploadUrl, java.time.Instant expiresAt) {
    }

    record CompleteUploadCommand(String checksumSha256, long sizeBytes) {
    }

    record ScanCommand(String verdict, String scanner) {
    }

    record DownloadIssued(String downloadUrl, java.time.Instant expiresAt) {
    }

    UploadInitiated initiateUpload(UUID actorId, InitiateUploadCommand command);

    Material completeUpload(UUID actorId, UUID materialId, CompleteUploadCommand command);

    Material recordScan(UUID materialId, ScanCommand command);

    Material revokeMaterial(UUID actorId, UUID materialId);

    Material updateMaterial(UUID actorId, UUID materialId, String license, boolean indexEligible);

    List<Material> listCourseMaterials(UUID actorId, UUID courseId);

    /** Materiais validados do curso para o aluno (matrícula ativa ou curso publicado). */
    List<Material> listPublishedCourseMaterials(UUID actorId, UUID courseId);

    DownloadIssued requestDownload(UUID actorId, UUID materialId);

    String resolveDownload(UUID materialId, String token);

    MaterialStatus accessForInternal(UUID materialId);
}

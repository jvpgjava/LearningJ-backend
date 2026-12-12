package br.org.educacao.education.material.application.usecase;

import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.material.application.port.in.MaterialUseCase;
import br.org.educacao.education.material.application.port.out.MaterialStore;
import br.org.educacao.education.material.application.port.out.UrlSigningPort;
import br.org.educacao.education.material.domain.model.Material;
import br.org.educacao.education.material.domain.model.MaterialStatus;
import br.org.educacao.education.shared.application.port.out.OutboxPort;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import br.org.educacao.education.shared.domain.exception.UnavailableException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MaterialService implements MaterialUseCase {

    static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "application/pdf", "video/mp4", "video/webm", "image/png", "image/jpeg",
            "image/webp", "application/zip", "text/plain", "text/markdown",
            "application/epub+zip");

    private static final Duration UPLOAD_TTL = Duration.ofMinutes(30);
    private static final Duration DOWNLOAD_TTL = Duration.ofMinutes(15);

    private final MaterialStore materials;
    private final CatalogStore catalog;
    private final LearningStore learning;
    private final CourseAccess access;
    private final UrlSigningPort signing;
    private final OutboxPort outbox;

    public MaterialService(MaterialStore materials, CatalogStore catalog, LearningStore learning,
                           CourseAccess access, UrlSigningPort signing, OutboxPort outbox) {
        this.materials = materials;
        this.catalog = catalog;
        this.learning = learning;
        this.access = access;
        this.signing = signing;
        this.outbox = outbox;
    }

    @Override
    @Transactional
    public UploadInitiated initiateUpload(UUID actorId, InitiateUploadCommand command) {
        Course course = access.requireCourse(command.courseId());
        access.requireEdit(actorId, course);
        if (!ALLOWED_MIME_TYPES.contains(command.mimeType())) {
            throw new IllegalArgumentException("mimeType não permitido: " + command.mimeType());
        }
        String fileName = Material.sanitizeFileName(command.fileName());
        UUID materialId = UUID.randomUUID();
        String storageKey = "courses/" + course.id() + "/materials/" + materialId + "/" + fileName;
        if (materials.findMaterialByStorageKey(storageKey).isPresent()) {
            throw new ConflictException("material já existe");
        }
        Material material = new Material(materialId, course.id(), actorId, fileName, storageKey,
                command.checksumSha256(), command.sizeBytes(), command.mimeType(),
                command.license(), command.indexEligible(), MaterialStatus.PENDING_UPLOAD,
                Instant.now());
        materials.saveMaterial(material);
        Instant expiresAt = Instant.now().plus(UPLOAD_TTL);
        materials.saveUploadSession(materialId, storageKey, expiresAt);
        String uploadUrl;
        try {
            uploadUrl = signing.storageUrl(storageKey)
                    + "?token=" + signing.signUpload(storageKey, expiresAt);
        } catch (IllegalStateException e) {
            throw new UnavailableException("storage não configurado");
        }
        return new UploadInitiated(material, uploadUrl, expiresAt);
    }

    @Override
    @Transactional
    public Material completeUpload(UUID actorId, UUID materialId, CompleteUploadCommand command) {
        Material material = requireMaterial(materialId);
        Course course = access.requireCourse(material.courseId());
        access.requireEdit(actorId, course);
        if (material.status() != MaterialStatus.PENDING_UPLOAD) {
            throw new ConflictException("material " + material.status() + " não aguarda upload");
        }
        Instant expiry = materials.findUploadSessionExpiry(materialId)
                .orElseThrow(() -> new ConflictException("sessão de upload não encontrada"));
        if (expiry.isBefore(Instant.now())) {
            throw new ConflictException("sessão de upload expirada");
        }
        if (!command.checksumSha256().equals(material.checksumSha256())
                || command.sizeBytes() != material.sizeBytes()) {
            throw new ConflictException("checksum ou tamanho divergente do declarado");
        }
        if (!materials.updateMaterialStatus(materialId, MaterialStatus.QUARANTINED,
                MaterialStatus.PENDING_UPLOAD)) {
            throw new ConflictException("material já teve o upload confirmado");
        }
        return withStatus(material, MaterialStatus.QUARANTINED);
    }

    @Override
    @Transactional
    public Material recordScan(UUID materialId, ScanCommand command) {
        Material material = requireMaterial(materialId);
        if (material.status() != MaterialStatus.QUARANTINED) {
            throw new ConflictException("somente material em quarentena pode ser escaneado");
        }
        MaterialStatus target;
        if ("CLEAN".equalsIgnoreCase(command.verdict())) {
            target = MaterialStatus.VALIDATED;
        } else if ("INFECTED".equalsIgnoreCase(command.verdict())) {
            target = MaterialStatus.REJECTED;
        } else {
            throw new IllegalArgumentException("verdict deve ser CLEAN ou INFECTED");
        }
        if (!materials.updateMaterialStatus(materialId, target, MaterialStatus.QUARANTINED)) {
            throw new ConflictException("material já foi escaneado");
        }
        Material updated = withStatus(material, target);
        if (target == MaterialStatus.VALIDATED) {
            outbox.publish(materialId, "material", "education.material.validated.v1",
                    "{\"materialId\":\"" + materialId + "\",\"courseId\":\""
                            + material.courseId() + "\",\"indexEligible\":"
                            + material.indexEligible()
                            + ",\"storageKey\":\"" + material.storageKey()
                            + "\",\"checksumSha256\":\"" + material.checksumSha256()
                            + "\",\"mimeType\":\"" + material.mimeType() + "\"}");
        }
        return updated;
    }

    @Override
    @Transactional
    public Material revokeMaterial(UUID actorId, UUID materialId) {
        Material material = requireMaterial(materialId);
        Course course = access.requireCourse(material.courseId());
        access.requireEdit(actorId, course);
        if (material.status() != MaterialStatus.VALIDATED
                && material.status() != MaterialStatus.QUARANTINED) {
            throw new ConflictException("material " + material.status() + " não pode ser revogado");
        }
        if (!materials.updateMaterialStatus(materialId, MaterialStatus.REVOKED,
                material.status())) {
            throw new ConflictException("material já mudou de estado");
        }
        outbox.publish(materialId, "material", "education.material.revoked.v1",
                "{\"materialId\":\"" + materialId + "\",\"courseId\":\"" + material.courseId()
                        + "\"}");
        return withStatus(material, MaterialStatus.REVOKED);
    }

    @Override
    @Transactional
    public Material updateMaterial(UUID actorId, UUID materialId, String license,
                                   boolean indexEligible) {
        Material material = requireMaterial(materialId);
        Course course = access.requireCourse(material.courseId());
        access.requireEdit(actorId, course);
        if (material.status() == MaterialStatus.REVOKED) {
            throw new ConflictException("material revogado não pode ser atualizado");
        }
        materials.updateMaterialMetadata(materialId, license, indexEligible);
        return new Material(material.id(), material.courseId(), material.ownerId(),
                material.fileName(), material.storageKey(), material.checksumSha256(),
                material.sizeBytes(), material.mimeType(), license, indexEligible,
                material.status(), material.createdAt());
    }

    @Override
    public List<Material> listPublishedCourseMaterials(UUID actorId, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requireView(actorId, course);
        return materials.listMaterialsByCourse(courseId).stream()
                .filter(m -> m.status() == MaterialStatus.VALIDATED)
                .toList();
    }

    @Override
    public List<Material> listCourseMaterials(UUID actorId, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requireView(actorId, course);
        return materials.listMaterialsByCourse(courseId);
    }

    @Override
    public DownloadIssued requestDownload(UUID actorId, UUID materialId) {
        Material material = requireMaterial(materialId);
        if (material.status() != MaterialStatus.VALIDATED) {
            throw new ForbiddenException("material não disponível para download");
        }
        Course course = access.requireCourse(material.courseId());
        boolean ownerOrCollaborator = access.canEdit(actorId, course);
        boolean enrolledStudent = course.status() == CourseStatus.PUBLISHED
                && learning.findEnrollment(actorId, course.id())
                        .map(e -> e.isActive()).orElse(false);
        if (!ownerOrCollaborator && !enrolledStudent) {
            throw new ForbiddenException("sem permissão para baixar este material");
        }
        Instant expiresAt = Instant.now().plus(DOWNLOAD_TTL);
        String token = signing.signDownload(materialId.toString(), expiresAt);
        return new DownloadIssued("/api/v1/materials/" + materialId + "/file?token=" + token,
                expiresAt);
    }

    @Override
    public String resolveDownload(UUID materialId, String token) {
        Material material = requireMaterial(materialId);
        if (material.status() != MaterialStatus.VALIDATED) {
            throw new ForbiddenException("material não disponível para download");
        }
        if (token == null || !signing.verifyDownload(materialId.toString(), token)) {
            throw new ForbiddenException("token de download inválido ou expirado");
        }
        try {
            return signing.storageUrl(material.storageKey());
        } catch (IllegalStateException e) {
            throw new UnavailableException("storage não configurado");
        }
    }

    @Override
    public MaterialStatus accessForInternal(UUID materialId) {
        return requireMaterial(materialId).status();
    }

    private Material requireMaterial(UUID materialId) {
        return materials.findMaterialById(materialId)
                .orElseThrow(() -> new NotFoundException("material não encontrado"));
    }

    private static Material withStatus(Material material, MaterialStatus status) {
        return new Material(material.id(), material.courseId(), material.ownerId(),
                material.fileName(), material.storageKey(), material.checksumSha256(),
                material.sizeBytes(), material.mimeType(), material.license(),
                material.indexEligible(), status, material.createdAt());
    }
}

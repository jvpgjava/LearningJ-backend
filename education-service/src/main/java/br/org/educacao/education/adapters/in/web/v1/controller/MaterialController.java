package br.org.educacao.education.adapters.in.web.v1.controller;

import br.org.educacao.education.adapters.in.web.v1.ActorResolver;
import br.org.educacao.education.adapters.in.web.v1.dto.request.CompleteUploadRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.InitiateUploadRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.UpdateMaterialRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.response.DownloadResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.MaterialResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.UploadInitiatedResponse;
import br.org.educacao.education.material.application.port.in.MaterialUseCase;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class MaterialController {

    private final MaterialUseCase materials;

    public MaterialController(MaterialUseCase materials) {
        this.materials = materials;
    }

    @PostMapping("/materials/uploads")
    public ResponseEntity<UploadInitiatedResponse> initiateUpload(
            Authentication authentication, @Valid @RequestBody InitiateUploadRequest request) {
        var initiated = materials.initiateUpload(ActorResolver.currentUserId(authentication),
                new MaterialUseCase.InitiateUploadCommand(request.courseId(), request.fileName(),
                        request.sizeBytes(), request.mimeType(), request.checksumSha256(),
                        request.license(),
                        Boolean.TRUE.equals(request.indexEligible())));
        return ResponseEntity.created(URI.create("/api/v1/materials/" + initiated.material().id()))
                .body(new UploadInitiatedResponse(initiated.material().id(),
                        initiated.material().storageKey(), initiated.uploadUrl(),
                        initiated.expiresAt()));
    }

    @PostMapping("/materials/{materialId}/complete")
    public MaterialResponse completeUpload(Authentication authentication,
                                           @PathVariable UUID materialId,
                                           @Valid @RequestBody CompleteUploadRequest request) {
        return MaterialResponse.from(materials.completeUpload(
                ActorResolver.currentUserId(authentication), materialId,
                new MaterialUseCase.CompleteUploadCommand(request.checksumSha256(),
                        request.sizeBytes())));
    }

    @PostMapping("/materials/{materialId}/revoke")
    public MaterialResponse revokeMaterial(Authentication authentication,
                                           @PathVariable UUID materialId) {
        return MaterialResponse.from(materials.revokeMaterial(
                ActorResolver.currentUserId(authentication), materialId));
    }

    @PatchMapping("/materials/{materialId}")
    public MaterialResponse updateMaterial(Authentication authentication,
                                           @PathVariable UUID materialId,
                                           @Valid @RequestBody UpdateMaterialRequest request) {
        return MaterialResponse.from(materials.updateMaterial(
                ActorResolver.currentUserId(authentication), materialId, request.license(),
                Boolean.TRUE.equals(request.indexEligible())));
    }

    @GetMapping("/creator/courses/{courseId}/materials")
    public List<MaterialResponse> listCourseMaterials(Authentication authentication,
                                                      @PathVariable UUID courseId) {
        return materials.listCourseMaterials(ActorResolver.currentUserId(authentication), courseId)
                .stream().map(MaterialResponse::from).toList();
    }

    @GetMapping("/courses/{courseId}/materials")
    public List<MaterialResponse> listPublishedCourseMaterials(Authentication authentication,
                                                               @PathVariable UUID courseId) {
        return materials
                .listPublishedCourseMaterials(ActorResolver.currentUserId(authentication),
                        courseId)
                .stream().map(MaterialResponse::from).toList();
    }

    @GetMapping("/materials/{materialId}/download")
    public DownloadResponse requestDownload(Authentication authentication,
                                            @PathVariable UUID materialId) {
        var issued = materials.requestDownload(ActorResolver.currentUserId(authentication),
                materialId);
        return new DownloadResponse(issued.downloadUrl(), issued.expiresAt());
    }

    @GetMapping("/materials/{materialId}/file")
    public ResponseEntity<Void> downloadFile(@PathVariable UUID materialId,
                                             @RequestParam String token) {
        String storageUrl = materials.resolveDownload(materialId, token);
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, storageUrl)
                .build();
    }
}

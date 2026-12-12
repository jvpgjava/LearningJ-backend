package br.org.educacao.education.adapters.in.web.v1.controller;

import br.org.educacao.education.adapters.in.web.v1.dto.request.ScanRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.response.MaterialAccessResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.MaterialResponse;
import br.org.educacao.education.material.application.port.in.MaterialUseCase;
import br.org.educacao.education.material.application.port.out.MaterialStore;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rotas internas (serviço-a-serviço, X-Service-Token). Nunca roteadas
 * publicamente pelo gateway.
 */
@RestController
@RequestMapping("/internal/v1/materials")
public class InternalMaterialController {

    private final MaterialUseCase materials;
    private final MaterialStore store;

    public InternalMaterialController(MaterialUseCase materials, MaterialStore store) {
        this.materials = materials;
        this.store = store;
    }

    @PostMapping("/{materialId}/scan")
    public MaterialResponse recordScan(@PathVariable UUID materialId,
                                       @Valid @RequestBody ScanRequest request) {
        return MaterialResponse.from(materials.recordScan(materialId,
                new MaterialUseCase.ScanCommand(request.verdict(), request.scanner())));
    }

    @GetMapping("/{materialId}/access")
    public MaterialAccessResponse access(@PathVariable UUID materialId) {
        var material = store.findMaterialById(materialId)
                .orElseThrow(() -> new br.org.educacao.education.shared.domain.exception
                        .NotFoundException("material não encontrado"));
        boolean validated = material.status().name().equals("VALIDATED");
        return new MaterialAccessResponse(materialId, material.courseId(), material.ownerId(),
                material.status().name(), material.indexEligible(),
                validated ? material.storageKey() : null,
                validated ? material.checksumSha256() : null,
                material.fileName(), material.mimeType(), material.sizeBytes(),
                material.license());
    }
}

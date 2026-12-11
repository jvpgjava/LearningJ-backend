package br.org.educacao.education.adapters.in.web.v1.controller;

import br.org.educacao.education.adapters.in.web.v1.ActorResolver;
import br.org.educacao.education.adapters.in.web.v1.dto.request.RevokeCertificateRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.ShareCertificateRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.response.CertificateResponses.CertificateResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.CertificateResponses.VerificationResponse;
import br.org.educacao.education.certificate.application.port.in.CertificateUseCase;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class CertificateController {

    private final CertificateUseCase certificates;

    public CertificateController(CertificateUseCase certificates) {
        this.certificates = certificates;
    }

    @GetMapping("/me/certificates")
    public List<CertificateResponse> listMyCertificates(Authentication authentication) {
        return certificates.listMyCertificates(ActorResolver.currentUserId(authentication))
                .stream().map(CertificateResponse::from).toList();
    }

    @GetMapping("/me/certificates/{certificateId}")
    public CertificateResponse getMyCertificate(Authentication authentication,
            @PathVariable UUID certificateId) {
        return CertificateResponse.from(certificates.getMyCertificate(
                ActorResolver.currentUserId(authentication), certificateId));
    }

    @GetMapping("/me/certificates/{certificateId}/download")
    public ResponseEntity<byte[]> downloadMyCertificate(Authentication authentication,
            @PathVariable UUID certificateId) {
        byte[] pdf = certificates.downloadMyCertificate(
                ActorResolver.currentUserId(authentication), certificateId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"certificado-" + certificateId + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PostMapping("/me/certificates/{certificateId}/share")
    public CertificateResponse setShared(Authentication authentication,
            @PathVariable UUID certificateId,
            @Valid @RequestBody ShareCertificateRequest request) {
        return CertificateResponse.from(certificates.setShared(
                ActorResolver.currentUserId(authentication), certificateId, request.shared()));
    }

    @PostMapping("/creator/certificates/{certificateId}/revoke")
    public CertificateResponse revokeCertificate(Authentication authentication,
            @PathVariable UUID certificateId,
            @Valid @RequestBody RevokeCertificateRequest request) {
        return CertificateResponse.from(certificates.revokeCertificate(
                ActorResolver.currentUserId(authentication), certificateId,
                request == null ? null : request.reason()));
    }

    @GetMapping("/certificates/verify/{code}")
    public VerificationResponse verifyByCode(@PathVariable String code) {
        return VerificationResponse.from(certificates.verifyByCode(code));
    }
}

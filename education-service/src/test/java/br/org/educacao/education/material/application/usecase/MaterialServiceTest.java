package br.org.educacao.education.material.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.material.application.port.in.MaterialUseCase.CompleteUploadCommand;
import br.org.educacao.education.material.application.port.in.MaterialUseCase.InitiateUploadCommand;
import br.org.educacao.education.material.application.port.in.MaterialUseCase.ScanCommand;
import br.org.educacao.education.material.application.port.out.MaterialStore;
import br.org.educacao.education.material.application.port.out.UrlSigningPort;
import br.org.educacao.education.material.domain.model.Material;
import br.org.educacao.education.material.domain.model.MaterialStatus;
import br.org.educacao.education.shared.application.port.out.OutboxPort;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MaterialServiceTest {

    @Mock
    MaterialStore materials;

    @Mock
    CatalogStore catalog;

    @Mock
    LearningStore learning;

    @Mock
    CourseAccess access;

    @Mock
    UrlSigningPort signing;

    @Mock
    OutboxPort outbox;

    private final UUID actor = UUID.randomUUID();
    private static final String CHECKSUM = "a".repeat(64);

    private MaterialService service() {
        return new MaterialService(materials, catalog, learning, access, signing, outbox);
    }

    private Course course() {
        return new Course(UUID.randomUUID(), "java-basico", "Java", CourseStatus.DRAFT);
    }

    private Material material(Course course, MaterialStatus status) {
        return new Material(UUID.randomUUID(), course.id(), actor, "aula.pdf",
                "courses/" + course.id() + "/materials/x/aula.pdf", CHECKSUM, 100,
                "application/pdf", null, true, status, Instant.now());
    }

    @Test
    void mimeNaoPermitidoERejeitado() {
        var service = service();
        Course course = course();
        when(access.requireCourse(course.id())).thenReturn(course);
        doNothing().when(access).requireEdit(actor, course);
        assertThrows(IllegalArgumentException.class, () -> service.initiateUpload(actor,
                new InitiateUploadCommand(course.id(), "x.exe", 100, "application/x-msdownload",
                        CHECKSUM, null, false)));
    }

    @Test
    void nomeComTraversalESanitizadoOuRejeitado() {
        var service = service();
        Course course = course();
        when(access.requireCourse(course.id())).thenReturn(course);
        doNothing().when(access).requireEdit(actor, course);
        assertThrows(IllegalArgumentException.class, () -> service.initiateUpload(actor,
                new InitiateUploadCommand(course.id(), "..", 100, "application/pdf",
                        CHECKSUM, null, false)));
    }

    @Test
    void completarComChecksumDivergenteDaConflito() {
        var service = service();
        Course course = course();
        Material pending = material(course, MaterialStatus.PENDING_UPLOAD);
        when(materials.findMaterialById(pending.id())).thenReturn(Optional.of(pending));
        when(access.requireCourse(course.id())).thenReturn(course);
        doNothing().when(access).requireEdit(actor, course);
        when(materials.findUploadSessionExpiry(pending.id()))
                .thenReturn(Optional.of(Instant.now().plusSeconds(60)));
        assertThrows(ConflictException.class, () -> service.completeUpload(actor, pending.id(),
                new CompleteUploadCommand("b".repeat(64), 100)));
    }

    @Test
    void completarValidoVaiParaQuarentena() {
        var service = service();
        Course course = course();
        Material pending = material(course, MaterialStatus.PENDING_UPLOAD);
        when(materials.findMaterialById(pending.id())).thenReturn(Optional.of(pending));
        when(access.requireCourse(course.id())).thenReturn(course);
        doNothing().when(access).requireEdit(actor, course);
        when(materials.findUploadSessionExpiry(pending.id()))
                .thenReturn(Optional.of(Instant.now().plusSeconds(60)));
        when(materials.updateMaterialStatus(pending.id(), MaterialStatus.QUARANTINED,
                MaterialStatus.PENDING_UPLOAD)).thenReturn(true);
        Material updated = service.completeUpload(actor, pending.id(),
                new CompleteUploadCommand(CHECKSUM, 100));
        assertEquals(MaterialStatus.QUARANTINED, updated.status());
    }

    @Test
    void scanLimpoValidaEEmiteEvento() {
        var service = service();
        Course course = course();
        Material quarantined = material(course, MaterialStatus.QUARANTINED);
        when(materials.findMaterialById(quarantined.id())).thenReturn(Optional.of(quarantined));
        when(materials.updateMaterialStatus(quarantined.id(), MaterialStatus.VALIDATED,
                MaterialStatus.QUARANTINED)).thenReturn(true);
        Material updated = service.recordScan(quarantined.id(),
                new ScanCommand("CLEAN", "clamav"));
        assertEquals(MaterialStatus.VALIDATED, updated.status());
        verify(outbox).publish(eq(quarantined.id()), eq("material"),
                eq("education.material.validated.v1"), any(String.class));
    }

    @Test
    void scanInfectadoRejeita() {
        var service = service();
        Course course = course();
        Material quarantined = material(course, MaterialStatus.QUARANTINED);
        when(materials.findMaterialById(quarantined.id())).thenReturn(Optional.of(quarantined));
        when(materials.updateMaterialStatus(quarantined.id(), MaterialStatus.REJECTED,
                MaterialStatus.QUARANTINED)).thenReturn(true);
        Material updated = service.recordScan(quarantined.id(),
                new ScanCommand("INFECTED", "clamav"));
        assertEquals(MaterialStatus.REJECTED, updated.status());
    }

    @Test
    void downloadDeMaterialEmQuarentenaENegado() {
        var service = service();
        Course course = course();
        Material quarantined = material(course, MaterialStatus.QUARANTINED);
        when(materials.findMaterialById(quarantined.id())).thenReturn(Optional.of(quarantined));
        assertThrows(br.org.educacao.education.shared.domain.exception.ForbiddenException.class,
                () -> service.requestDownload(actor, quarantined.id()));
    }

    @Test
    void revogarValidadoEmiteEvento() {
        var service = service();
        Course course = course();
        Material validated = material(course, MaterialStatus.VALIDATED);
        when(materials.findMaterialById(validated.id())).thenReturn(Optional.of(validated));
        when(access.requireCourse(course.id())).thenReturn(course);
        doNothing().when(access).requireEdit(actor, course);
        when(materials.updateMaterialStatus(validated.id(), MaterialStatus.REVOKED,
                MaterialStatus.VALIDATED)).thenReturn(true);
        Material revoked = service.revokeMaterial(actor, validated.id());
        assertEquals(MaterialStatus.REVOKED, revoked.status());
        verify(outbox).publish(eq(validated.id()), eq("material"),
                eq("education.material.revoked.v1"), any(String.class));
    }
}

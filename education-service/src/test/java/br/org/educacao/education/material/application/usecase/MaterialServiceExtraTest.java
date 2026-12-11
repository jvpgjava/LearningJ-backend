package br.org.educacao.education.material.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.material.application.port.in.MaterialUseCase.CompleteUploadCommand;
import br.org.educacao.education.material.application.port.in.MaterialUseCase.InitiateUploadCommand;
import br.org.educacao.education.material.application.port.out.MaterialStore;
import br.org.educacao.education.material.application.port.out.UrlSigningPort;
import br.org.educacao.education.material.domain.model.Material;
import br.org.educacao.education.material.domain.model.MaterialStatus;
import br.org.educacao.education.shared.application.port.out.OutboxPort;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MaterialServiceExtraTest {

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
    private final UUID courseId = UUID.randomUUID();
    private static final String CHECKSUM = "a".repeat(64);

    private MaterialService service() {
        return new MaterialService(materials, catalog, learning, access, signing, outbox);
    }

    private Course course(CourseStatus status) {
        return new Course(courseId, "java-basico", "Java", status);
    }

    private Material material(MaterialStatus status) {
        return new Material(UUID.randomUUID(), courseId, actor, "aula.pdf",
                "courses/" + courseId + "/materials/x/aula.pdf", CHECKSUM, 100,
                "application/pdf", null, true, status, Instant.now());
    }

    @Test
    void iniciarUploadRetornaUrlAssinada() {
        var service = service();
        Course draft = course(CourseStatus.DRAFT);
        when(access.requireCourse(courseId)).thenReturn(draft);
        doNothing().when(access).requireEdit(actor, draft);
        when(signing.storageUrl(any(String.class))).thenReturn("http://storage/k");
        when(signing.signUpload(any(String.class), any(Instant.class))).thenReturn("tok");
        var initiated = service.initiateUpload(actor, new InitiateUploadCommand(courseId,
                "aula.pdf", 100, "application/pdf", CHECKSUM, "CC-BY", true));
        assertEquals(MaterialStatus.PENDING_UPLOAD, initiated.material().status());
        assertTrue(initiated.uploadUrl().contains("tok"));
    }

    @Test
    void completarComSessaoExpiradaDaConflito() {
        var service = service();
        Course draft = course(CourseStatus.DRAFT);
        Material pending = material(MaterialStatus.PENDING_UPLOAD);
        when(materials.findMaterialById(pending.id())).thenReturn(Optional.of(pending));
        when(access.requireCourse(courseId)).thenReturn(draft);
        doNothing().when(access).requireEdit(actor, draft);
        when(materials.findUploadSessionExpiry(pending.id()))
                .thenReturn(Optional.of(Instant.now().minusSeconds(10)));
        assertThrows(ConflictException.class, () -> service.completeUpload(actor, pending.id(),
                new CompleteUploadCommand(CHECKSUM, 100)));
    }

    @Test
    void downloadParaDono() {
        var service = service();
        Course published = course(CourseStatus.PUBLISHED);
        Material validated = material(MaterialStatus.VALIDATED);
        when(materials.findMaterialById(validated.id())).thenReturn(Optional.of(validated));
        when(access.requireCourse(courseId)).thenReturn(published);
        when(access.canEdit(actor, published)).thenReturn(true);
        when(signing.signDownload(any(String.class), any(Instant.class))).thenReturn("tok");
        var issued = service.requestDownload(actor, validated.id());
        assertTrue(issued.downloadUrl().contains("tok"));
    }

    @Test
    void downloadParaAlunoMatriculado() {
        var service = service();
        Course published = course(CourseStatus.PUBLISHED);
        Material validated = material(MaterialStatus.VALIDATED);
        when(materials.findMaterialById(validated.id())).thenReturn(Optional.of(validated));
        when(access.requireCourse(courseId)).thenReturn(published);
        when(access.canEdit(actor, published)).thenReturn(false);
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(
                new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE, Instant.now(), null)));
        when(signing.signDownload(any(String.class), any(Instant.class))).thenReturn("tok");
        assertTrue(service.requestDownload(actor, validated.id()).downloadUrl()
                .contains("tok"));
    }

    @Test
    void downloadParaEstranhoENegado() {
        var service = service();
        Course published = course(CourseStatus.PUBLISHED);
        Material validated = material(MaterialStatus.VALIDATED);
        when(materials.findMaterialById(validated.id())).thenReturn(Optional.of(validated));
        when(access.requireCourse(courseId)).thenReturn(published);
        when(access.canEdit(actor, published)).thenReturn(false);
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.empty());
        assertThrows(ForbiddenException.class,
                () -> service.requestDownload(actor, validated.id()));
    }

    @Test
    void resolverDownloadComTokenInvalidoENegado() {
        var service = service();
        Material validated = material(MaterialStatus.VALIDATED);
        when(materials.findMaterialById(validated.id())).thenReturn(Optional.of(validated));
        when(signing.verifyDownload(any(String.class), any(String.class))).thenReturn(false);
        assertThrows(ForbiddenException.class,
                () -> service.resolveDownload(validated.id(), "ruim"));
    }

    @Test
    void resolverDownloadValidoRetornaUrlDoStorage() {
        var service = service();
        Material validated = material(MaterialStatus.VALIDATED);
        when(materials.findMaterialById(validated.id())).thenReturn(Optional.of(validated));
        when(signing.verifyDownload(any(String.class), any(String.class))).thenReturn(true);
        when(signing.storageUrl(any(String.class))).thenReturn("http://storage/k");
        assertEquals("http://storage/k", service.resolveDownload(validated.id(), "tok"));
    }

    @Test
    void atualizarMaterialRevogadoDaConflito() {
        var service = service();
        Course draft = course(CourseStatus.DRAFT);
        Material revoked = material(MaterialStatus.REVOKED);
        when(materials.findMaterialById(revoked.id())).thenReturn(Optional.of(revoked));
        when(access.requireCourse(courseId)).thenReturn(draft);
        doNothing().when(access).requireEdit(actor, draft);
        assertThrows(ConflictException.class,
                () -> service.updateMaterial(actor, revoked.id(), "CC-BY", false));
    }

    @Test
    void acessoInternoRetornaStatus() {
        var service = service();
        Material validated = material(MaterialStatus.VALIDATED);
        when(materials.findMaterialById(validated.id())).thenReturn(Optional.of(validated));
        assertEquals(MaterialStatus.VALIDATED, service.accessForInternal(validated.id()));
    }
}

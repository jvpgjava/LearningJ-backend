package br.org.educacao.education.authoring.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import br.org.educacao.education.authoring.application.port.out.AuthoringStore;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.query.CourseDetail;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.application.usecase.CourseDetailAssembler;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.material.application.port.out.MaterialStore;
import br.org.educacao.education.material.domain.model.Material;
import br.org.educacao.education.material.domain.model.MaterialStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CreatorStudioServiceExtraTest {

    @Mock
    CatalogStore catalog;

    @Mock
    AuthoringStore authoring;

    @Mock
    MaterialStore materials;

    @Mock
    LearningStore learning;

    @Mock
    CourseAccess access;

    @Mock
    CourseDetailAssembler assembler;

    private final UUID actor = UUID.randomUUID();

    private CreatorStudioService service() {
        return new CreatorStudioService(catalog, authoring, materials, learning, access,
                assembler);
    }

    private Material material(UUID courseId, MaterialStatus status, boolean eligible) {
        return new Material(UUID.randomUUID(), courseId, actor, "a.pdf", "k",
                "a".repeat(64), 10, "application/pdf", null, eligible, status, Instant.now());
    }

    @Test
    void dashboardContaAprovadosEArquivados() {
        when(catalog.listCoursesByOwnerOrCollaborator(actor)).thenReturn(List.of(
                new Course(UUID.randomUUID(), "a", "A", CourseStatus.APPROVED),
                new Course(UUID.randomUUID(), "b", "B", CourseStatus.ARCHIVED)));
        var dashboard = service().dashboard(actor);
        assertEquals(1, dashboard.approved());
        assertEquals(1, dashboard.archived());
        assertEquals(0, dashboard.draft());
        assertEquals(0, dashboard.totalEnrollments());
    }

    @Test
    void metricasComMediaDeProgresso() {
        UUID courseId = UUID.randomUUID();
        Course course = new Course(courseId, "a", "A", CourseStatus.PUBLISHED);
        when(access.requireCourse(courseId)).thenReturn(course);
        UUID activeUser = UUID.randomUUID();
        UUID inactiveUser = UUID.randomUUID();
        Enrollment active = new Enrollment(activeUser, courseId, EnrollmentStatus.ACTIVE,
                Instant.now(), null);
        Enrollment cancelled = new Enrollment(inactiveUser, courseId,
                EnrollmentStatus.CANCELLED, Instant.now(), null);
        when(learning.listEnrollmentsByCourse(courseId)).thenReturn(List.of(active, cancelled));
        when(catalog.countLessonsByCourse(courseId)).thenReturn(4);
        when(learning.countCompletedLessons(activeUser, courseId)).thenReturn(2L);
        when(materials.listMaterialsByCourse(courseId)).thenReturn(List.of(
                material(courseId, MaterialStatus.VALIDATED, true),
                material(courseId, MaterialStatus.QUARANTINED, true),
                material(courseId, MaterialStatus.REVOKED, false)));
        var metrics = service().courseMetrics(actor, courseId);
        assertEquals(2, metrics.enrollments());
        assertEquals(1, metrics.activeEnrollments());
        assertEquals(50.0, metrics.averageProgressPercent());
        assertEquals(1, metrics.materialsValidated());
        assertEquals(1, metrics.materialsQuarantined());
    }

    @Test
    void metricasSemAulasTemMediaZero() {
        UUID courseId = UUID.randomUUID();
        Course course = new Course(courseId, "a", "A", CourseStatus.PUBLISHED);
        when(access.requireCourse(courseId)).thenReturn(course);
        when(learning.listEnrollmentsByCourse(courseId)).thenReturn(List.of());
        when(catalog.countLessonsByCourse(courseId)).thenReturn(0);
        when(materials.listMaterialsByCourse(courseId)).thenReturn(List.of());
        var metrics = service().courseMetrics(actor, courseId);
        assertEquals(0.0, metrics.averageProgressPercent());
        assertEquals(0, metrics.lessons());
    }

    @Test
    void previewDevolveDetalheMontado() {
        UUID courseId = UUID.randomUUID();
        Course course = new Course(courseId, "a", "A", CourseStatus.DRAFT);
        CourseDetail detail = new CourseDetail(course, null, List.of(), List.of(),
                List.of(), List.of(), null);
        when(access.requireCourse(courseId)).thenReturn(course);
        when(catalog.findScheduledAt(courseId)).thenReturn(Optional.empty());
        when(assembler.assemble(course, null)).thenReturn(detail);
        assertEquals(detail, service().previewCourse(actor, courseId));
    }

    @Test
    void indexStatusRevogado() {
        UUID courseId = UUID.randomUUID();
        Course course = new Course(courseId, "a", "A", CourseStatus.PUBLISHED);
        when(access.requireCourse(courseId)).thenReturn(course);
        when(materials.listMaterialsByCourse(courseId)).thenReturn(
                List.of(material(courseId, MaterialStatus.REVOKED, true)));
        var statuses = service().indexStatus(actor, courseId);
        assertEquals("REVOKED", statuses.get(0).indexStatus());
    }
}

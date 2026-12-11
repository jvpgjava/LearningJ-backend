package br.org.educacao.education.authoring.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import br.org.educacao.education.authoring.application.port.out.AuthoringStore;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.application.usecase.CourseDetailAssembler;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.material.application.port.out.MaterialStore;
import br.org.educacao.education.material.domain.model.Material;
import br.org.educacao.education.material.domain.model.MaterialStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CreatorStudioServiceTest {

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

    @Test
    void dashboardContaPorStatus() {
        var service = service();
        UUID courseId = UUID.randomUUID();
        when(catalog.listCoursesByOwnerOrCollaborator(actor)).thenReturn(List.of(
                new Course(courseId, "a", "A", CourseStatus.DRAFT),
                new Course(UUID.randomUUID(), "b", "B", CourseStatus.IN_REVIEW),
                new Course(UUID.randomUUID(), "c", "C", CourseStatus.PUBLISHED)));
        when(learning.countActiveEnrollments(courseId)).thenReturn(3L);
        when(learning.countCompletedEnrollments(courseId)).thenReturn(1L);
        var dashboard = service.dashboard(actor);
        assertEquals(1, dashboard.draft());
        assertEquals(1, dashboard.inReview());
        assertEquals(1, dashboard.published());
        assertEquals(3, dashboard.totalEnrollments());
        assertEquals(1, dashboard.totalCompletions());
    }

    @Test
    void indexStatusDerivadoDosMetadados() {
        var service = service();
        UUID courseId = UUID.randomUUID();
        Course course = new Course(courseId, "a", "A", CourseStatus.PUBLISHED);
        when(access.requireCourse(courseId)).thenReturn(course);
        Material validated = new Material(UUID.randomUUID(), courseId, actor, "a.pdf", "k",
                "a".repeat(64), 10, "application/pdf", null, true, MaterialStatus.VALIDATED,
                Instant.now());
        Material quarantined = new Material(UUID.randomUUID(), courseId, actor, "b.pdf", "k2",
                "a".repeat(64), 10, "application/pdf", null, true, MaterialStatus.QUARANTINED,
                Instant.now());
        when(materials.listMaterialsByCourse(courseId))
                .thenReturn(List.of(validated, quarantined));
        var statuses = service.indexStatus(actor, courseId);
        assertEquals("PENDING_INDEX", statuses.get(0).indexStatus());
        assertEquals("NOT_ELIGIBLE", statuses.get(1).indexStatus());
    }
}

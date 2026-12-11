package br.org.educacao.education.authoring.application.usecase;

import br.org.educacao.education.authoring.application.port.in.CreatorStudioUseCase;
import br.org.educacao.education.authoring.application.port.out.AuthoringStore;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.query.CourseDetail;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.application.usecase.CourseDetailAssembler;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.material.application.port.out.MaterialStore;
import br.org.educacao.education.material.domain.model.MaterialStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class CreatorStudioService implements CreatorStudioUseCase {

    private final CatalogStore catalog;
    private final AuthoringStore authoring;
    private final MaterialStore materials;
    private final LearningStore learning;
    private final CourseAccess access;
    private final CourseDetailAssembler assembler;

    public CreatorStudioService(CatalogStore catalog, AuthoringStore authoring,
                                MaterialStore materials, LearningStore learning,
                                CourseAccess access, CourseDetailAssembler assembler) {
        this.catalog = catalog;
        this.authoring = authoring;
        this.materials = materials;
        this.learning = learning;
        this.access = access;
        this.assembler = assembler;
    }

    @Override
    public Dashboard dashboard(UUID actorId) {
        List<Course> courses = catalog.listCoursesByOwnerOrCollaborator(actorId);
        long totalEnrollments = 0;
        long totalCompletions = 0;
        for (Course course : courses) {
            totalEnrollments += learning.countActiveEnrollments(course.id());
            totalCompletions += learning.countCompletedEnrollments(course.id());
        }
        List<CourseSummary> recent = courses.stream().limit(5)
                .map(c -> new CourseSummary(c.id(), c.slug(), c.title(), c.status().name()))
                .toList();
        return new Dashboard(
                count(courses, CourseStatus.DRAFT),
                count(courses, CourseStatus.IN_REVIEW),
                count(courses, CourseStatus.APPROVED),
                count(courses, CourseStatus.PUBLISHED),
                count(courses, CourseStatus.ARCHIVED),
                count(courses, CourseStatus.IN_REVIEW),
                totalEnrollments, totalCompletions, recent);
    }

    @Override
    public CourseDetail previewCourse(UUID actorId, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requireView(actorId, course);
        return assembler.assemble(course, catalog.findScheduledAt(courseId).orElse(null));
    }

    @Override
    public CourseMetrics courseMetrics(UUID actorId, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requireView(actorId, course);
        List<Enrollment> enrollments = learning.listEnrollmentsByCourse(courseId);
        long active = enrollments.stream().filter(Enrollment::isActive).count();
        long completions = enrollments.stream().filter(Enrollment::isCompleted).count();
        long totalLessons = catalog.countLessonsByCourse(courseId);
        double average = 0.0;
        if (totalLessons > 0 && active > 0) {
            long sum = 0;
            long counted = 0;
            for (Enrollment enrollment : enrollments) {
                if (!enrollment.isActive()) {
                    continue;
                }
                sum += learning.countCompletedLessons(enrollment.userId(), courseId);
                counted++;
            }
            average = counted == 0 ? 0.0 : (sum * 100.0) / (counted * totalLessons);
        }
        long validated = materials.listMaterialsByCourse(courseId).stream()
                .filter(m -> m.status() == MaterialStatus.VALIDATED).count();
        long quarantined = materials.listMaterialsByCourse(courseId).stream()
                .filter(m -> m.status() == MaterialStatus.QUARANTINED).count();
        return new CourseMetrics(courseId, enrollments.size(), active, completions, average,
                totalLessons, validated, quarantined);
    }

    @Override
    public List<MaterialIndexStatus> indexStatus(UUID actorId, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requireView(actorId, course);
        return materials.listMaterialsByCourse(courseId).stream()
                .map(m -> new MaterialIndexStatus(m.id(), m.fileName(), m.status().name(),
                        m.indexEligible(), deriveIndexStatus(m.status(), m.indexEligible())))
                .toList();
    }

    /**
     * Status derivado dos metadados locais. A confirmação de indexação pelo
     * Knowledge (knowledge.document.indexed.v1) chega na F04; até lá,
     * material validado e elegível fica PENDING_INDEX.
     */
    private static String deriveIndexStatus(MaterialStatus status, boolean indexEligible) {
        if (status == MaterialStatus.VALIDATED && indexEligible) {
            return "PENDING_INDEX";
        }
        if (status == MaterialStatus.REVOKED) {
            return "REVOKED";
        }
        return "NOT_ELIGIBLE";
    }

    private static long count(List<Course> courses, CourseStatus status) {
        return courses.stream().filter(c -> c.status() == status).count();
    }
}

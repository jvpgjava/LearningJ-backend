package br.org.educacao.education.authoring.application.port.in;

import br.org.educacao.education.catalog.application.query.CourseDetail;
import java.util.List;
import java.util.UUID;

public interface CreatorStudioUseCase {

    record Dashboard(long draft, long inReview, long approved, long published, long archived,
                     long pendingReviews, long totalEnrollments, long totalCompletions,
                     List<CourseSummary> recentCourses) {
    }

    record CourseSummary(UUID id, String slug, String title, String status) {
    }

    record CourseMetrics(UUID courseId, long enrollments, long activeEnrollments,
                         long completions, double averageProgressPercent, long lessons,
                         long materialsValidated, long materialsQuarantined) {
    }

    record MaterialIndexStatus(UUID materialId, String fileName, String status,
                               boolean indexEligible, String indexStatus) {
    }

    Dashboard dashboard(UUID actorId);

    CourseDetail previewCourse(UUID actorId, UUID courseId);

    CourseMetrics courseMetrics(UUID actorId, UUID courseId);

    List<MaterialIndexStatus> indexStatus(UUID actorId, UUID courseId);
}

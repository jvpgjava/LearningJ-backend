package br.org.educacao.education.adapters.in.web.v1.dto.response;

import br.org.educacao.education.authoring.application.port.in.CreatorStudioUseCase.CourseMetrics;
import br.org.educacao.education.authoring.application.port.in.CreatorStudioUseCase.Dashboard;
import br.org.educacao.education.authoring.application.port.in.CreatorStudioUseCase.MaterialIndexStatus;
import java.util.List;
import java.util.UUID;

public final class StudioResponses {

    private StudioResponses() {
    }

    public record DashboardResponse(long draft, long inReview, long approved, long published,
                                    long archived, long pendingReviews, long totalEnrollments,
                                    long totalCompletions,
                                    List<CourseSummary> recentCourses) {

        public static DashboardResponse from(Dashboard dashboard) {
            return new DashboardResponse(dashboard.draft(), dashboard.inReview(),
                    dashboard.approved(), dashboard.published(), dashboard.archived(),
                    dashboard.pendingReviews(), dashboard.totalEnrollments(),
                    dashboard.totalCompletions(),
                    dashboard.recentCourses().stream()
                            .map(c -> new CourseSummary(c.id(), c.slug(), c.title(), c.status()))
                            .toList());
        }
    }

    public record CourseSummary(UUID id, String slug, String title, String status) {
    }

    public record MetricsResponse(UUID courseId, long enrollments, long activeEnrollments,
                                  long completions, double averageProgressPercent, long lessons,
                                  long materialsValidated, long materialsQuarantined) {

        public static MetricsResponse from(CourseMetrics metrics) {
            return new MetricsResponse(metrics.courseId(), metrics.enrollments(),
                    metrics.activeEnrollments(), metrics.completions(),
                    metrics.averageProgressPercent(), metrics.lessons(),
                    metrics.materialsValidated(), metrics.materialsQuarantined());
        }
    }

    public record IndexStatusResponse(UUID materialId, String fileName, String status,
                                      boolean indexEligible, String indexStatus) {

        public static IndexStatusResponse from(MaterialIndexStatus status) {
            return new IndexStatusResponse(status.materialId(), status.fileName(),
                    status.status(), status.indexEligible(), status.indexStatus());
        }
    }
}

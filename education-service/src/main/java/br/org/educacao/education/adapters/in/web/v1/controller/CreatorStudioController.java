package br.org.educacao.education.adapters.in.web.v1.controller;

import br.org.educacao.education.adapters.in.web.v1.ActorResolver;
import br.org.educacao.education.adapters.in.web.v1.dto.response.CourseDetailResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.StudioResponses.DashboardResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.StudioResponses.IndexStatusResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.StudioResponses.MetricsResponse;
import br.org.educacao.education.authoring.application.port.in.CreatorStudioUseCase;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/creator")
public class CreatorStudioController {

    private final CreatorStudioUseCase studio;

    public CreatorStudioController(CreatorStudioUseCase studio) {
        this.studio = studio;
    }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard(Authentication authentication) {
        return DashboardResponse.from(studio.dashboard(ActorResolver.currentUserId(authentication)));
    }

    @GetMapping("/courses/{courseId}/preview")
    public CourseDetailResponse previewCourse(Authentication authentication,
                                              @PathVariable UUID courseId) {
        return CourseDetailResponse.from(
                studio.previewCourse(ActorResolver.currentUserId(authentication), courseId));
    }

    @GetMapping("/courses/{courseId}/metrics")
    public MetricsResponse courseMetrics(Authentication authentication,
                                         @PathVariable UUID courseId) {
        return MetricsResponse.from(
                studio.courseMetrics(ActorResolver.currentUserId(authentication), courseId));
    }

    @GetMapping("/courses/{courseId}/index-status")
    public List<IndexStatusResponse> indexStatus(Authentication authentication,
                                                 @PathVariable UUID courseId) {
        return studio.indexStatus(ActorResolver.currentUserId(authentication), courseId).stream()
                .map(IndexStatusResponse::from).toList();
    }
}

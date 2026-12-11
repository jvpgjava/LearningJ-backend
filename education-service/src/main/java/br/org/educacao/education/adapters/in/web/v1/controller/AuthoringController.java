package br.org.educacao.education.adapters.in.web.v1.controller;

import br.org.educacao.education.adapters.in.web.v1.ActorResolver;
import br.org.educacao.education.adapters.in.web.v1.dto.request.AddCollaboratorRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.ReviewRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.ScheduleRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.UpdateCollaboratorRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.response.AuthoringResponses.CollaboratorResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.AuthoringResponses.ReviewResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.AuthoringResponses.RevisionResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.CourseSummaryResponse;
import br.org.educacao.education.authoring.application.port.in.AuthoringUseCase;
import br.org.educacao.education.authoring.domain.model.ReviewDecision;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/creator")
public class AuthoringController {

    private final AuthoringUseCase authoring;

    public AuthoringController(AuthoringUseCase authoring) {
        this.authoring = authoring;
    }

    @GetMapping("/courses/{courseId}/collaborators")
    public List<CollaboratorResponse> listCollaborators(Authentication authentication,
                                                        @PathVariable UUID courseId) {
        return authoring.listCollaborators(ActorResolver.currentUserId(authentication), courseId)
                .stream().map(CollaboratorResponse::from).toList();
    }

    @PostMapping("/courses/{courseId}/collaborators")
    public CollaboratorResponse addCollaborator(Authentication authentication,
                                                @PathVariable UUID courseId,
                                                @Valid @RequestBody AddCollaboratorRequest request) {
        return CollaboratorResponse.from(authoring.addCollaborator(
                ActorResolver.currentUserId(authentication), courseId,
                new AuthoringUseCase.AddCollaboratorCommand(request.userId(),
                        Boolean.TRUE.equals(request.canEdit()),
                        Boolean.TRUE.equals(request.canPublish()))));
    }

    @PatchMapping("/courses/{courseId}/collaborators/{userId}")
    public CollaboratorResponse updateCollaborator(Authentication authentication,
                                                   @PathVariable UUID courseId,
                                                   @PathVariable UUID userId,
                                                   @Valid @RequestBody UpdateCollaboratorRequest request) {
        return CollaboratorResponse.from(authoring.updateCollaborator(
                ActorResolver.currentUserId(authentication), courseId, userId,
                new AuthoringUseCase.UpdateCollaboratorCommand(
                        Boolean.TRUE.equals(request.canEdit()),
                        Boolean.TRUE.equals(request.canPublish()))));
    }

    @DeleteMapping("/courses/{courseId}/collaborators/{userId}")
    public ResponseEntity<Void> removeCollaborator(Authentication authentication,
                                                   @PathVariable UUID courseId,
                                                   @PathVariable UUID userId) {
        authoring.removeCollaborator(ActorResolver.currentUserId(authentication), courseId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/courses/{courseId}/submit-review")
    public CourseSummaryResponse submitReview(Authentication authentication,
                                              @PathVariable UUID courseId) {
        return CourseSummaryResponse.from(
                authoring.submitReview(ActorResolver.currentUserId(authentication), courseId));
    }

    @PostMapping("/courses/{courseId}/review")
    public ReviewResponse reviewCourse(Authentication authentication,
                                       @PathVariable UUID courseId,
                                       @Valid @RequestBody ReviewRequest request) {
        return ReviewResponse.from(authoring.reviewCourse(
                ActorResolver.currentUserId(authentication), courseId,
                new AuthoringUseCase.ReviewCommand(
                        ReviewDecision.valueOf(request.decision().toUpperCase()),
                        request.comment())));
    }

    @PostMapping("/courses/{courseId}/publish")
    public CourseSummaryResponse publishCourse(Authentication authentication,
                                               @PathVariable UUID courseId) {
        return CourseSummaryResponse.from(
                authoring.publishCourse(ActorResolver.currentUserId(authentication), courseId));
    }

    @PostMapping("/courses/{courseId}/archive")
    public CourseSummaryResponse archiveCourse(Authentication authentication,
                                               @PathVariable UUID courseId) {
        return CourseSummaryResponse.from(
                authoring.archiveCourse(ActorResolver.currentUserId(authentication), courseId));
    }

    @PostMapping("/courses/{courseId}/schedule")
    public CourseSummaryResponse schedulePublication(Authentication authentication,
                                                     @PathVariable UUID courseId,
                                                     @Valid @RequestBody ScheduleRequest request) {
        return CourseSummaryResponse.from(authoring.schedulePublication(
                ActorResolver.currentUserId(authentication), courseId, request.publishAt()));
    }

    @GetMapping("/courses/{courseId}/revisions")
    public List<RevisionResponse> listRevisions(Authentication authentication,
                                                @PathVariable UUID courseId) {
        return authoring.listRevisions(ActorResolver.currentUserId(authentication), courseId)
                .stream().map(RevisionResponse::from).toList();
    }

    @PostMapping("/courses/{courseId}/revisions/{version}/restore")
    public CourseSummaryResponse restoreRevision(Authentication authentication,
                                                 @PathVariable UUID courseId,
                                                 @PathVariable int version) {
        return CourseSummaryResponse.from(authoring.restoreRevision(
                ActorResolver.currentUserId(authentication), courseId, version));
    }

    @GetMapping("/review-queue")
    public List<CourseSummaryResponse> listReviewQueue(Authentication authentication) {
        return authoring.listReviewQueue(ActorResolver.currentUserId(authentication)).stream()
                .map(CourseSummaryResponse::from).toList();
    }
}

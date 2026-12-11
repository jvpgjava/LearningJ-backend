package br.org.educacao.education.adapters.in.web.v1.controller;

import br.org.educacao.education.adapters.in.web.v1.ActorResolver;
import br.org.educacao.education.adapters.in.web.v1.dto.request.AddPathCourseRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.CreatePathRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.ReviewProjectRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.SubmitProjectRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.response.PathResponses.PathCourseResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.PathResponses.PathProgressResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.PathResponses.PathResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.PathResponses.ProjectSubmissionResponse;
import br.org.educacao.education.path.application.port.in.PathUseCase;
import br.org.educacao.education.path.application.port.in.PathUseCase.AddCourseCommand;
import br.org.educacao.education.path.application.port.in.PathUseCase.CreatePathCommand;
import br.org.educacao.education.path.application.port.in.PathUseCase.SubmitProjectCommand;
import jakarta.validation.Valid;
import java.net.URI;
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
@RequestMapping("/api/v1")
public class PathController {

    private final PathUseCase paths;

    public PathController(PathUseCase paths) {
        this.paths = paths;
    }

    @GetMapping("/paths")
    public List<PathResponse> listPublishedPaths() {
        return paths.listPublishedPaths().stream().map(PathResponse::from).toList();
    }

    @GetMapping("/paths/{pathId}")
    public PathResponse getPath(Authentication authentication, @PathVariable UUID pathId) {
        return PathResponse.from(
                paths.getPath(ActorResolver.currentUserId(authentication), pathId));
    }

    @GetMapping("/paths/{pathId}/courses")
    public List<PathCourseResponse> listPathCourses(Authentication authentication,
            @PathVariable UUID pathId) {
        return paths.listPathCourses(ActorResolver.currentUserId(authentication), pathId)
                .stream().map(PathCourseResponse::from).toList();
    }

    @GetMapping("/paths/{pathId}/progress")
    public PathProgressResponse myPathProgress(Authentication authentication,
            @PathVariable UUID pathId) {
        return PathProgressResponse.from(
                paths.myPathProgress(ActorResolver.currentUserId(authentication), pathId));
    }

    @PostMapping("/paths/{pathId}/projects")
    public ResponseEntity<ProjectSubmissionResponse> submitProject(
            Authentication authentication, @PathVariable UUID pathId,
            @Valid @RequestBody SubmitProjectRequest request) {
        var created = paths.submitProject(ActorResolver.currentUserId(authentication), pathId,
                new SubmitProjectCommand(request.title(), request.description(),
                        request.portfolioUrl()));
        return ResponseEntity
                .created(URI.create("/api/v1/paths/" + pathId + "/projects/" + created.id()))
                .body(ProjectSubmissionResponse.from(created));
    }

    @PostMapping("/creator/paths")
    public ResponseEntity<PathResponse> createPath(Authentication authentication,
            @Valid @RequestBody CreatePathRequest request) {
        var created = paths.createPath(ActorResolver.currentUserId(authentication),
                new CreatePathCommand(request.title(), request.description()));
        return ResponseEntity.created(URI.create("/api/v1/paths/" + created.id()))
                .body(PathResponse.from(created));
    }

    @PatchMapping("/creator/paths/{pathId}")
    public PathResponse updatePath(Authentication authentication, @PathVariable UUID pathId,
            @Valid @RequestBody CreatePathRequest request) {
        return PathResponse.from(paths.updatePath(ActorResolver.currentUserId(authentication),
                pathId, new CreatePathCommand(request.title(), request.description())));
    }

    @PostMapping("/creator/paths/{pathId}/publish")
    public PathResponse publishPath(Authentication authentication, @PathVariable UUID pathId) {
        return PathResponse.from(
                paths.publishPath(ActorResolver.currentUserId(authentication), pathId));
    }

    @PostMapping("/creator/paths/{pathId}/courses")
    public ResponseEntity<PathCourseResponse> addCourse(Authentication authentication,
            @PathVariable UUID pathId, @Valid @RequestBody AddPathCourseRequest request) {
        var added = paths.addCourse(ActorResolver.currentUserId(authentication), pathId,
                new AddCourseCommand(request.courseId(), request.prerequisiteCourseId()));
        return ResponseEntity
                .created(URI.create("/api/v1/paths/" + pathId + "/courses/"
                        + added.courseId()))
                .body(PathCourseResponse.from(added));
    }

    @DeleteMapping("/creator/paths/{pathId}/courses/{courseId}")
    public ResponseEntity<Void> removeCourse(Authentication authentication,
            @PathVariable UUID pathId, @PathVariable UUID courseId) {
        paths.removeCourse(ActorResolver.currentUserId(authentication), pathId, courseId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/creator/paths/{pathId}/projects")
    public List<ProjectSubmissionResponse> listProjectSubmissions(
            Authentication authentication, @PathVariable UUID pathId) {
        return paths.listProjectSubmissions(ActorResolver.currentUserId(authentication), pathId)
                .stream().map(ProjectSubmissionResponse::from).toList();
    }

    @PostMapping("/creator/paths/{pathId}/projects/{submissionId}/feedback")
    public ProjectSubmissionResponse reviewProject(Authentication authentication,
            @PathVariable UUID pathId, @PathVariable UUID submissionId,
            @Valid @RequestBody ReviewProjectRequest request) {
        return ProjectSubmissionResponse.from(paths.reviewProject(
                ActorResolver.currentUserId(authentication), pathId, submissionId,
                request.feedback()));
    }
}

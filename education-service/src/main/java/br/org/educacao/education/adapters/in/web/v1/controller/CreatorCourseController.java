package br.org.educacao.education.adapters.in.web.v1.controller;

import br.org.educacao.education.adapters.in.web.v1.ActorResolver;
import br.org.educacao.education.adapters.in.web.v1.dto.request.CreateBlockRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.CreateCourseRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.CreateLessonRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.CreateModuleRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.UpdateBlockRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.UpdateCourseRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.UpdateLessonRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.UpdateModuleRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.response.AuthoringResponses.BlockResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.AuthoringResponses.LessonResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.AuthoringResponses.ModuleResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.CourseDetailResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.CourseSummaryResponse;
import br.org.educacao.education.catalog.application.port.in.CreatorCourseUseCase;
import br.org.educacao.education.catalog.domain.model.BlockKind;
import br.org.educacao.education.catalog.domain.model.CourseLevel;
import br.org.educacao.education.catalog.domain.model.LessonKind;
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
@RequestMapping("/api/v1/creator/courses")
public class CreatorCourseController {

    private final CreatorCourseUseCase courses;

    public CreatorCourseController(CreatorCourseUseCase courses) {
        this.courses = courses;
    }

    @PostMapping
    public ResponseEntity<CourseSummaryResponse> createCourse(
            Authentication authentication, @Valid @RequestBody CreateCourseRequest request) {
        UUID actorId = ActorResolver.currentUserId(authentication);
        var created = courses.createCourse(actorId, new CreatorCourseUseCase.CreateCourseCommand(
                request.slug(), request.title(), request.description(),
                parseLevel(request.level()), request.workloadHours(), request.coverUrl(),
                request.categorySlug(), request.tagSlugs(), request.objectives(),
                request.prerequisiteIds()));
        return ResponseEntity.created(URI.create("/api/v1/creator/courses/" + created.id()))
                .body(CourseSummaryResponse.from(created));
    }

    @GetMapping
    public List<CourseSummaryResponse> listOwnCourses(Authentication authentication) {
        return courses.listOwnCourses(ActorResolver.currentUserId(authentication)).stream()
                .map(CourseSummaryResponse::from).toList();
    }

    @GetMapping("/{courseId}")
    public CourseDetailResponse getOwnCourse(Authentication authentication,
                                             @PathVariable UUID courseId) {
        return CourseDetailResponse.from(
                courses.getOwnCourse(ActorResolver.currentUserId(authentication), courseId));
    }

    @PatchMapping("/{courseId}")
    public CourseSummaryResponse updateCourse(Authentication authentication,
                                              @PathVariable UUID courseId,
                                              @Valid @RequestBody UpdateCourseRequest request) {
        UUID actorId = ActorResolver.currentUserId(authentication);
        var updated = courses.updateCourse(actorId, courseId,
                new CreatorCourseUseCase.UpdateCourseCommand(request.title(),
                        request.description(), parseLevel(request.level()),
                        request.workloadHours(), request.coverUrl(), request.categorySlug(),
                        request.tagSlugs(), request.objectives(), request.prerequisiteIds(),
                        request.expectedVersion()));
        return CourseSummaryResponse.from(updated);
    }

    @PostMapping("/{courseId}/modules")
    public ResponseEntity<ModuleResponse> addModule(Authentication authentication,
                                                    @PathVariable UUID courseId,
                                                    @Valid @RequestBody CreateModuleRequest request) {
        var module = courses.addModule(ActorResolver.currentUserId(authentication), courseId,
                new CreatorCourseUseCase.CreateModuleCommand(request.title(),
                        request.position() == null ? -1 : request.position()));
        return ResponseEntity.created(URI.create("/api/v1/creator/courses/" + courseId
                        + "/modules/" + module.id()))
                .body(ModuleResponse.from(module));
    }

    @PatchMapping("/{courseId}/modules/{moduleId}")
    public ModuleResponse updateModule(Authentication authentication,
                                       @PathVariable UUID courseId,
                                       @PathVariable UUID moduleId,
                                       @Valid @RequestBody UpdateModuleRequest request) {
        return ModuleResponse.from(courses.updateModule(
                ActorResolver.currentUserId(authentication), courseId, moduleId,
                new CreatorCourseUseCase.UpdateModuleCommand(request.title(), request.position(),
                        request.expectedVersion())));
    }

    @DeleteMapping("/{courseId}/modules/{moduleId}")
    public ResponseEntity<Void> deleteModule(Authentication authentication,
                                             @PathVariable UUID courseId,
                                             @PathVariable UUID moduleId) {
        courses.deleteModule(ActorResolver.currentUserId(authentication), courseId, moduleId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{courseId}/modules/{moduleId}/lessons")
    public ResponseEntity<LessonResponse> addLesson(Authentication authentication,
                                                    @PathVariable UUID courseId,
                                                    @PathVariable UUID moduleId,
                                                    @Valid @RequestBody CreateLessonRequest request) {
        var lesson = courses.addLesson(ActorResolver.currentUserId(authentication), courseId,
                moduleId, new CreatorCourseUseCase.CreateLessonCommand(request.title(),
                        request.position() == null ? -1 : request.position(),
                        parseLessonKind(request.kind())));
        return ResponseEntity.created(URI.create("/api/v1/creator/courses/" + courseId
                        + "/modules/" + moduleId + "/lessons/" + lesson.id()))
                .body(LessonResponse.from(lesson));
    }

    @PatchMapping("/{courseId}/modules/{moduleId}/lessons/{lessonId}")
    public LessonResponse updateLesson(Authentication authentication,
                                       @PathVariable UUID courseId,
                                       @PathVariable UUID moduleId,
                                       @PathVariable UUID lessonId,
                                       @Valid @RequestBody UpdateLessonRequest request) {
        return LessonResponse.from(courses.updateLesson(
                ActorResolver.currentUserId(authentication), courseId, moduleId, lessonId,
                new CreatorCourseUseCase.UpdateLessonCommand(request.title(), request.position(),
                        parseLessonKind(request.kind()), request.expectedVersion())));
    }

    @DeleteMapping("/{courseId}/modules/{moduleId}/lessons/{lessonId}")
    public ResponseEntity<Void> deleteLesson(Authentication authentication,
                                             @PathVariable UUID courseId,
                                             @PathVariable UUID moduleId,
                                             @PathVariable UUID lessonId) {
        courses.deleteLesson(ActorResolver.currentUserId(authentication), courseId, moduleId,
                lessonId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{courseId}/modules/{moduleId}/lessons/{lessonId}/blocks")
    public ResponseEntity<BlockResponse> addBlock(Authentication authentication,
                                                  @PathVariable UUID courseId,
                                                  @PathVariable UUID moduleId,
                                                  @PathVariable UUID lessonId,
                                                  @Valid @RequestBody CreateBlockRequest request) {
        var block = courses.addBlock(ActorResolver.currentUserId(authentication), courseId,
                moduleId, lessonId, new CreatorCourseUseCase.CreateBlockCommand(
                        parseBlockKind(request.kind()), request.content(),
                        request.position() == null ? -1 : request.position()));
        return ResponseEntity.created(URI.create("/api/v1/creator/courses/" + courseId
                        + "/modules/" + moduleId + "/lessons/" + lessonId + "/blocks/"
                        + block.id()))
                .body(BlockResponse.from(block));
    }

    @PatchMapping("/{courseId}/modules/{moduleId}/lessons/{lessonId}/blocks/{blockId}")
    public BlockResponse updateBlock(Authentication authentication,
                                     @PathVariable UUID courseId,
                                     @PathVariable UUID moduleId,
                                     @PathVariable UUID lessonId,
                                     @PathVariable UUID blockId,
                                     @Valid @RequestBody UpdateBlockRequest request) {
        return BlockResponse.from(courses.updateBlock(
                ActorResolver.currentUserId(authentication), courseId, moduleId, lessonId, blockId,
                new CreatorCourseUseCase.UpdateBlockCommand(parseBlockKind(request.kind()),
                        request.content(), request.position())));
    }

    @DeleteMapping("/{courseId}/modules/{moduleId}/lessons/{lessonId}/blocks/{blockId}")
    public ResponseEntity<Void> deleteBlock(Authentication authentication,
                                            @PathVariable UUID courseId,
                                            @PathVariable UUID moduleId,
                                            @PathVariable UUID lessonId,
                                            @PathVariable UUID blockId) {
        courses.deleteBlock(ActorResolver.currentUserId(authentication), courseId, moduleId,
                lessonId, blockId);
        return ResponseEntity.noContent().build();
    }

    private static CourseLevel parseLevel(String level) {
        return level == null ? CourseLevel.ALL : CourseLevel.valueOf(level.toUpperCase());
    }

    private static LessonKind parseLessonKind(String kind) {
        return kind == null ? null : LessonKind.valueOf(kind.toUpperCase());
    }

    private static BlockKind parseBlockKind(String kind) {
        return kind == null ? null : BlockKind.valueOf(kind.toUpperCase());
    }
}

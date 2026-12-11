package br.org.educacao.education.adapters.in.web.v1.controller;

import br.org.educacao.education.adapters.in.web.v1.ActorResolver;
import br.org.educacao.education.adapters.in.web.v1.dto.request.BookmarkRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.CreateNoteRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.UpdateNoteRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.UpdateProgressRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.response.LearningResponses.EnrollmentResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.LearningResponses.NoteResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.LearningResponses.ProgressResponse;
import br.org.educacao.education.learning.application.port.in.LearningUseCase;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class LearningController {

    private final LearningUseCase learning;

    public LearningController(LearningUseCase learning) {
        this.learning = learning;
    }

    @PostMapping("/courses/{courseId}/enrollments")
    public ResponseEntity<EnrollmentResponse> enroll(Authentication authentication,
                                                     @PathVariable UUID courseId) {
        UUID actorId = ActorResolver.currentUserId(authentication);
        learning.enroll(actorId, courseId);
        var view = learning.listMyEnrollments(actorId).stream()
                .filter(v -> v.enrollment().courseId().equals(courseId))
                .findFirst()
                .orElseThrow();
        return ResponseEntity.created(URI.create("/api/v1/me/enrollments/" + courseId))
                .body(EnrollmentResponse.from(view));
    }

    @DeleteMapping("/courses/{courseId}/enrollments")
    public ResponseEntity<Void> cancelEnrollment(Authentication authentication,
                                                 @PathVariable UUID courseId) {
        learning.cancelEnrollment(ActorResolver.currentUserId(authentication), courseId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me/enrollments")
    public List<EnrollmentResponse> listMyEnrollments(Authentication authentication) {
        return learning.listMyEnrollments(ActorResolver.currentUserId(authentication)).stream()
                .map(EnrollmentResponse::from).toList();
    }

    @PutMapping("/lessons/{lessonId}/progress")
    public ProgressResponse updateProgress(Authentication authentication,
                                           @PathVariable UUID lessonId,
                                           @Valid @RequestBody UpdateProgressRequest request) {
        return ProgressResponse.from(learning.updateProgress(
                ActorResolver.currentUserId(authentication), lessonId,
                new LearningUseCase.UpdateProgressCommand(request.positionSeconds(),
                        Boolean.TRUE.equals(request.completed()))));
    }

    @GetMapping("/lessons/{lessonId}/progress")
    public ProgressResponse getProgress(Authentication authentication,
                                        @PathVariable UUID lessonId) {
        return ProgressResponse.from(
                learning.getProgress(ActorResolver.currentUserId(authentication), lessonId));
    }

    @PostMapping("/me/notes")
    public ResponseEntity<NoteResponse> createNote(Authentication authentication,
                                                   @Valid @RequestBody CreateNoteRequest request) {
        var note = learning.createNote(ActorResolver.currentUserId(authentication),
                request.lessonId(), request.content());
        return ResponseEntity.created(URI.create("/api/v1/me/notes/" + note.id()))
                .body(NoteResponse.from(note));
    }

    @GetMapping("/me/notes")
    public List<NoteResponse> listMyNotes(Authentication authentication) {
        return learning.listMyNotes(ActorResolver.currentUserId(authentication)).stream()
                .map(NoteResponse::from).toList();
    }

    @PatchMapping("/me/notes/{noteId}")
    public NoteResponse updateNote(Authentication authentication,
                                   @PathVariable UUID noteId,
                                   @Valid @RequestBody UpdateNoteRequest request) {
        return NoteResponse.from(learning.updateNote(
                ActorResolver.currentUserId(authentication), noteId, request.content()));
    }

    @DeleteMapping("/me/notes/{noteId}")
    public ResponseEntity<Void> deleteNote(Authentication authentication,
                                           @PathVariable UUID noteId) {
        learning.deleteNote(ActorResolver.currentUserId(authentication), noteId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/me/bookmarks")
    public ResponseEntity<Void> addBookmark(Authentication authentication,
                                            @Valid @RequestBody BookmarkRequest request) {
        learning.addBookmark(ActorResolver.currentUserId(authentication), request.lessonId());
        return ResponseEntity.created(
                URI.create("/api/v1/me/bookmarks/" + request.lessonId())).build();
    }

    @DeleteMapping("/me/bookmarks/{lessonId}")
    public ResponseEntity<Void> removeBookmark(Authentication authentication,
                                               @PathVariable UUID lessonId) {
        learning.removeBookmark(ActorResolver.currentUserId(authentication), lessonId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me/bookmarks")
    public List<UUID> listMyBookmarks(Authentication authentication) {
        return learning.listMyBookmarks(ActorResolver.currentUserId(authentication));
    }
}

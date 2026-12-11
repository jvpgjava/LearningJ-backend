package br.org.educacao.education.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.education.learning.application.port.in.LearningUseCase;
import br.org.educacao.education.learning.application.port.in.LearningUseCase.EnrollmentView;
import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.learning.domain.model.LessonProgress;
import br.org.educacao.education.learning.domain.model.Note;
import br.org.educacao.education.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.education.shared.infrastructure.web.GlobalExceptionHandler;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = LearningController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class LearningControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    LearningUseCase learning;

    @TestConfiguration
    static class MockJwtDecoderConfig {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }
    }

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID COURSE_ID = UUID.randomUUID();
    private static final UUID LESSON_ID = UUID.randomUUID();
    private static final UUID NOTE_ID = UUID.randomUUID();

    @Test
    void matricularERetornarPainel() throws Exception {
        Enrollment enrollment = new Enrollment(ACTOR, COURSE_ID, EnrollmentStatus.ACTIVE,
                Instant.now(), null);
        when(learning.enroll(any(UUID.class), any(UUID.class))).thenReturn(enrollment);
        when(learning.listMyEnrollments(any(UUID.class))).thenReturn(List.of(
                new EnrollmentView(enrollment, "java-basico", "Java Básico", 0.0, null)));
        mockMvc.perform(post("/api/v1/courses/" + COURSE_ID + "/enrollments")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.courseSlug").value("java-basico"));
        mockMvc.perform(get("/api/v1/me/enrollments")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ACTIVE"));
        mockMvc.perform(delete("/api/v1/courses/" + COURSE_ID + "/enrollments")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isNoContent());
    }

    @Test
    void progresso() throws Exception {
        LessonProgress progress = new LessonProgress(ACTOR, LESSON_ID, COURSE_ID, 30, false,
                Instant.now());
        when(learning.updateProgress(any(UUID.class), any(UUID.class), any()))
                .thenReturn(progress);
        when(learning.getProgress(any(UUID.class), any(UUID.class))).thenReturn(progress);
        mockMvc.perform(put("/api/v1/lessons/" + LESSON_ID + "/progress")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"positionSeconds\":30,\"completed\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.positionSeconds").value(30));
        mockMvc.perform(get("/api/v1/lessons/" + LESSON_ID + "/progress")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk());
    }

    @Test
    void notasEFavoritos() throws Exception {
        Note note = new Note(NOTE_ID, ACTOR, LESSON_ID, "anotação", Instant.now(), Instant.now());
        when(learning.createNote(any(UUID.class), any(UUID.class), any())).thenReturn(note);
        when(learning.listMyNotes(any(UUID.class))).thenReturn(List.of(note));
        when(learning.updateNote(any(UUID.class), any(UUID.class), any())).thenReturn(note);
        when(learning.listMyBookmarks(any(UUID.class))).thenReturn(List.of(LESSON_ID));
        mockMvc.perform(post("/api/v1/me/notes")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lessonId\":\"" + LESSON_ID + "\",\"content\":\"anotação\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value("anotação"));
        mockMvc.perform(get("/api/v1/me/notes")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/me/notes/" + NOTE_ID)
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"nova\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/me/notes/" + NOTE_ID)
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/v1/me/bookmarks")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lessonId\":\"" + LESSON_ID + "\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/me/bookmarks")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value(LESSON_ID.toString()));
        mockMvc.perform(delete("/api/v1/me/bookmarks/" + LESSON_ID)
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isNoContent());
    }

    @Test
    void progressoSemJwtRetorna401() throws Exception {
        mockMvc.perform(put("/api/v1/lessons/" + LESSON_ID + "/progress")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"positionSeconds\":0,\"completed\":false}"))
                .andExpect(status().isUnauthorized());
    }
}

package br.org.educacao.education.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.education.authoring.application.port.in.AuthoringUseCase;
import br.org.educacao.education.authoring.domain.model.Review;
import br.org.educacao.education.authoring.domain.model.ReviewDecision;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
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

@WebMvcTest(controllers = AuthoringController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class AuthoringControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    AuthoringUseCase authoring;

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

    private Course course(CourseStatus status) {
        return new Course(COURSE_ID, "java-basico", "Java", status);
    }

    @Test
    void submitReviewSemJwtRetorna401() throws Exception {
        mockMvc.perform(post("/api/v1/creator/courses/" + COURSE_ID + "/submit-review"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void submitReviewRetornaCursoEmRevisao() throws Exception {
        when(authoring.submitReview(any(UUID.class), any(UUID.class)))
                .thenReturn(course(CourseStatus.IN_REVIEW));
        mockMvc.perform(post("/api/v1/creator/courses/" + COURSE_ID + "/submit-review")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"));
    }

    @Test
    void reviewRetornaParecer() throws Exception {
        when(authoring.reviewCourse(any(UUID.class), any(UUID.class), any()))
                .thenReturn(new Review(UUID.randomUUID(), COURSE_ID, ACTOR,
                        ReviewDecision.APPROVE, "ok", Instant.now()));
        mockMvc.perform(post("/api/v1/creator/courses/" + COURSE_ID + "/review")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"comment\":\"ok\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("APPROVE"));
    }

    @Test
    void reviewComDecisaoInvalidaRetorna400() throws Exception {
        mockMvc.perform(post("/api/v1/creator/courses/" + COURSE_ID + "/review")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"TALVEZ\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void publishEArchive() throws Exception {
        when(authoring.publishCourse(any(UUID.class), any(UUID.class)))
                .thenReturn(course(CourseStatus.PUBLISHED));
        when(authoring.archiveCourse(any(UUID.class), any(UUID.class)))
                .thenReturn(course(CourseStatus.ARCHIVED));
        mockMvc.perform(post("/api/v1/creator/courses/" + COURSE_ID + "/publish")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
        mockMvc.perform(post("/api/v1/creator/courses/" + COURSE_ID + "/archive")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
    }

    @Test
    void colaboradoresERevisoes() throws Exception {
        when(authoring.listCollaborators(any(UUID.class), any(UUID.class)))
                .thenReturn(List.of());
        when(authoring.listRevisions(any(UUID.class), any(UUID.class)))
                .thenReturn(List.of());
        when(authoring.listReviewQueue(any(UUID.class)))
                .thenReturn(List.of(course(CourseStatus.IN_REVIEW)));
        mockMvc.perform(get("/api/v1/creator/courses/" + COURSE_ID + "/collaborators")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/creator/courses/" + COURSE_ID + "/revisions")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/creator/review-queue")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("IN_REVIEW"));
    }

    @Test
    void agendarPublicacao() throws Exception {
        when(authoring.schedulePublication(any(UUID.class), any(UUID.class), any()))
                .thenReturn(course(CourseStatus.APPROVED));
        mockMvc.perform(post("/api/v1/creator/courses/" + COURSE_ID + "/schedule")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publishAt\":\"2026-12-20T10:00:00Z\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }
}

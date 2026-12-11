package br.org.educacao.education.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.education.authoring.application.port.in.CreatorStudioUseCase;
import br.org.educacao.education.catalog.application.query.CourseDetail;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.education.shared.infrastructure.web.GlobalExceptionHandler;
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
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = CreatorStudioController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class CreatorStudioControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    CreatorStudioUseCase studio;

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

    @Test
    void dashboard() throws Exception {
        when(studio.dashboard(any(UUID.class))).thenReturn(new CreatorStudioUseCase.Dashboard(
                1, 0, 0, 2, 0, 0, 10, 3, List.of()));
        mockMvc.perform(get("/api/v1/creator/dashboard")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.draft").value(1))
                .andExpect(jsonPath("$.published").value(2))
                .andExpect(jsonPath("$.totalEnrollments").value(10));
    }

    @Test
    void previewMetricasEIndexacao() throws Exception {
        Course course = new Course(COURSE_ID, "java-basico", "Java Básico", CourseStatus.DRAFT);
        when(studio.previewCourse(any(UUID.class), any(UUID.class)))
                .thenReturn(new CourseDetail(course, null, List.of(), List.of(), List.of(),
                        List.of(), null));
        when(studio.courseMetrics(any(UUID.class), any(UUID.class)))
                .thenReturn(new CreatorStudioUseCase.CourseMetrics(COURSE_ID, 5, 4, 1, 50.0, 3,
                        2, 0));
        when(studio.indexStatus(any(UUID.class), any(UUID.class)))
                .thenReturn(List.of(new CreatorStudioUseCase.MaterialIndexStatus(
                        UUID.randomUUID(), "a.pdf", "VALIDATED", true, "PENDING_INDEX")));
        mockMvc.perform(get("/api/v1/creator/courses/" + COURSE_ID + "/preview")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("java-basico"));
        mockMvc.perform(get("/api/v1/creator/courses/" + COURSE_ID + "/metrics")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrollments").value(5));
        mockMvc.perform(get("/api/v1/creator/courses/" + COURSE_ID + "/index-status")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].indexStatus").value("PENDING_INDEX"));
    }
}

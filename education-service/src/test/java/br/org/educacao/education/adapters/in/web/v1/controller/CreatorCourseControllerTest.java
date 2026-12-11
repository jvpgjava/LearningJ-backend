package br.org.educacao.education.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.education.catalog.application.port.in.CreatorCourseUseCase;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.education.shared.infrastructure.web.GlobalExceptionHandler;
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

@WebMvcTest(controllers = CreatorCourseController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class CreatorCourseControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    CreatorCourseUseCase courses;

    @TestConfiguration
    static class MockJwtDecoderConfig {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }
    }

    private static final UUID ACTOR = UUID.randomUUID();

    @Test
    void criarCursoSemJwtRetorna401() throws Exception {
        mockMvc.perform(post("/api/v1/creator/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slug\":\"java-basico\",\"title\":\"Java Básico\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void criarCursoComJwtRetorna201() throws Exception {
        Course created = new Course(UUID.randomUUID(), "java-basico", "Java Básico",
                CourseStatus.DRAFT);
        when(courses.createCourse(any(UUID.class), any())).thenReturn(created);
        mockMvc.perform(post("/api/v1/creator/courses")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slug\":\"java-basico\",\"title\":\"Java Básico\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("java-basico"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void slugInvalidoRetorna400() throws Exception {
        mockMvc.perform(post("/api/v1/creator/courses")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slug\":\"Java Básico!\",\"title\":\"Java Básico\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation_failed"));
    }

    @Test
    void slugDuplicadoRetorna409() throws Exception {
        when(courses.createCourse(any(UUID.class), any()))
                .thenThrow(new ConflictException("slug já existe"));
        mockMvc.perform(post("/api/v1/creator/courses")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slug\":\"java-basico\",\"title\":\"Java Básico\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("conflict"));
    }
}

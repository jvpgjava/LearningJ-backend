package br.org.educacao.education.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.education.catalog.application.port.in.PublicCatalogUseCase;
import br.org.educacao.education.catalog.application.query.CatalogFilter;
import br.org.educacao.education.catalog.application.query.CourseDetail;
import br.org.educacao.education.catalog.application.query.PageResult;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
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

@WebMvcTest(controllers = PublicCatalogController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class PublicCatalogControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    PublicCatalogUseCase catalog;

    @TestConfiguration
    static class MockJwtDecoderConfig {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }
    }

    @Test
    void catalogoPublicoSemAutenticacao() throws Exception {
        Course course = new Course(UUID.randomUUID(), "java-basico", "Java Básico",
                CourseStatus.PUBLISHED);
        when(catalog.listPublishedCourses(any(CatalogFilter.class), anyInt(), anyInt()))
                .thenReturn(new PageResult<>(List.of(course), 1, 0, 20));
        mockMvc.perform(get("/api/v1/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].slug").value("java-basico"));
    }

    @Test
    void cursoNaoPublicadoRetorna404() throws Exception {
        when(catalog.getPublishedCourse("rascunho"))
                .thenThrow(new NotFoundException("curso não encontrado"));
        mockMvc.perform(get("/api/v1/courses/rascunho"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("not_found"));
    }

    @Test
    void detalhePublicadoRetornaConteudo() throws Exception {
        Course course = new Course(UUID.randomUUID(), "java-basico", "Java Básico",
                CourseStatus.PUBLISHED);
        CourseDetail detail = new CourseDetail(course, null, List.of(), List.of(),
                List.of(), List.of(), null);
        when(catalog.getPublishedCourse("java-basico")).thenReturn(detail);
        mockMvc.perform(get("/api/v1/courses/java-basico"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("java-basico"))
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    void sortInvalidoRetorna400() throws Exception {
        mockMvc.perform(get("/api/v1/courses").param("sort", "senha"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("bad_request"));
    }
}

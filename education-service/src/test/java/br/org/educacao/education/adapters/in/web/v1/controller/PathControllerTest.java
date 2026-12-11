package br.org.educacao.education.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.education.path.application.port.in.PathUseCase;
import br.org.educacao.education.path.domain.model.LearningPath;
import br.org.educacao.education.path.domain.model.PathStatus;
import br.org.educacao.education.path.domain.model.PortfolioUrl;
import br.org.educacao.education.path.domain.model.ProjectSubmission;
import br.org.educacao.education.path.domain.model.SubmissionStatus;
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

@WebMvcTest(controllers = PathController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class PathControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    PathUseCase paths;

    @TestConfiguration
    static class MockJwtDecoderConfig {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }
    }

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID PATH_ID = UUID.randomUUID();

    @Test
    void listarTrilhasPublicas() throws Exception {
        when(paths.listPublishedPaths()).thenReturn(List.of(
                new LearningPath(PATH_ID, "Trilha Java", null, ACTOR, PathStatus.PUBLISHED,
                        Instant.now())));
        mockMvc.perform(get("/api/v1/paths")
                        .with(jwt().jwt(j -> j.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Trilha Java"));
    }

    @Test
    void entregarProjetoComUrlLocalRetorna400() throws Exception {
        when(paths.submitProject(any(), any(), any())).thenThrow(
                new IllegalArgumentException("URL de portfólio não pode apontar para rede local"));
        mockMvc.perform(post("/api/v1/paths/" + PATH_ID + "/projects")
                        .with(jwt().jwt(j -> j.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Projeto","portfolioUrl":"https://192.168.0.1/x"}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void entregarProjetoValidoRetorna201() throws Exception {
        when(paths.submitProject(any(), any(), any())).thenReturn(new ProjectSubmission(
                UUID.randomUUID(), PATH_ID, ACTOR, "Projeto", null,
                new PortfolioUrl("https://github.com/jvpgjava/projeto"),
                SubmissionStatus.SUBMITTED, null, Instant.now(), null));
        mockMvc.perform(post("/api/v1/paths/" + PATH_ID + "/projects")
                        .with(jwt().jwt(j -> j.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Projeto",
                                 "portfolioUrl":"https://github.com/jvpgjava/projeto"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
    }
}

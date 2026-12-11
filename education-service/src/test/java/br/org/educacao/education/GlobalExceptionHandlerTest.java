package br.org.educacao.education;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.education.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.education.shared.infrastructure.web.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.mockito.Mockito;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = TestController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class GlobalExceptionHandlerTest {

    @Autowired
    MockMvc mockMvc;

    @TestConfiguration
    static class MockJwtDecoderConfig {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }
    }

    @Test
    void corpoInvalidoRetornaProblemDetails400() throws Exception {
        mockMvc.perform(post("/test/validation").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation_failed"))
                .andExpect(jsonPath("$.traceId").exists())
                .andExpect(jsonPath("$.stackTrace").doesNotExist());
    }

    @Test
    void corpoMalformadoRetornaProblemDetails400() throws Exception {
        mockMvc.perform(post("/test/validation").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalido"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("bad_request"));
    }

    @Test
    void erroInesperadoRetornaProblemDetails500SemVazamento() throws Exception {
        mockMvc.perform(post("/test/error").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("internal_error"))
                .andExpect(jsonPath("$.detail").value("Erro interno"));
    }

    @Test
    void semTokenRetorna401() throws Exception {
        mockMvc.perform(post("/test/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"x\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void proibidoRetornaProblemDetails403() throws Exception {
        mockMvc.perform(get("/test/forbidden").with(jwt()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("forbidden"));
    }

    @Test
    void naoEncontradoRetornaProblemDetails404() throws Exception {
        mockMvc.perform(get("/test/not-found").with(jwt()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("not_found"));
    }

    @Test
    void conflitoRetornaProblemDetails409() throws Exception {
        mockMvc.perform(get("/test/conflict").with(jwt()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("conflict"));
    }

    @Test
    void indisponivelRetornaProblemDetails503() throws Exception {
        mockMvc.perform(get("/test/unavailable").with(jwt()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("unavailable"));
    }

}

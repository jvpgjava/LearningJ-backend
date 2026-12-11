package br.org.educacao.identity.access.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.identity.access.application.port.in.AccessCheckUseCase;
import br.org.educacao.identity.access.domain.model.AccessDecision;
import br.org.educacao.identity.profile.application.port.in.SyncProfileUseCase;
import br.org.educacao.identity.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.identity.shared.infrastructure.web.GlobalExceptionHandler;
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
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = AccessCheckController.class,
        properties = {
                "oidc.issuer-uri=http://localhost:18080/realms/learningj",
                "internal.service-token=test-service-token"})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class AccessCheckControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    AccessCheckUseCase accessCheck;

    @TestConfiguration
    static class TestBeans {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }

        @Bean
        AccessCheckUseCase accessCheckUseCase() {
            return Mockito.mock(AccessCheckUseCase.class);
        }

        @Bean
        SyncProfileUseCase syncProfileUseCase() {
            return Mockito.mock(SyncProfileUseCase.class);
        }
    }

    private static final String BODY = """
            {"userId":"11111111-1111-1111-1111-111111111111","action":"course:edit",
             "scopeType":"COURSE","scopeId":"22222222-2222-2222-2222-222222222222"}""";

    @Test
    void comServiceTokenRetornaDecisao() throws Exception {
        when(accessCheck.check(any(), any(), any(), any()))
                .thenReturn(AccessDecision.allow("grant:x", 4, null));
        mockMvc.perform(post("/internal/v1/access/check")
                        .header("X-Service-Token", "test-service-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true))
                .andExpect(jsonPath("$.revision").value(4));
    }

    @Test
    void semServiceTokenRetorna401() throws Exception {
        mockMvc.perform(post("/internal/v1/access/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void serviceTokenErradoRetorna401() throws Exception {
        mockMvc.perform(post("/internal/v1/access/check")
                        .header("X-Service-Token", "errado")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void decisaoNegadaRetornaAllowedFalse() throws Exception {
        when(accessCheck.check(any(), any(), any(), any()))
                .thenReturn(AccessDecision.deny("no_active_grant", 2));
        mockMvc.perform(post("/internal/v1/access/check")
                        .header("X-Service-Token", "test-service-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(false))
                .andExpect(jsonPath("$.reason").value("no_active_grant"));
    }
}

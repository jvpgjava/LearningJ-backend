package br.org.educacao.education.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.education.material.application.port.in.MaterialUseCase;
import br.org.educacao.education.material.application.port.out.MaterialStore;
import br.org.educacao.education.material.domain.model.Material;
import br.org.educacao.education.material.domain.model.MaterialStatus;
import br.org.educacao.education.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.education.shared.infrastructure.web.GlobalExceptionHandler;
import java.time.Instant;
import java.util.Optional;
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

@WebMvcTest(controllers = InternalMaterialController.class,
        properties = {
                "oidc.issuer-uri=http://localhost:18080/realms/learningj",
                "internal.service-token=token-de-teste"})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class InternalMaterialControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    MaterialUseCase materials;

    @MockitoBean
    MaterialStore store;

    @TestConfiguration
    static class MockJwtDecoderConfig {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }
    }

    private static final UUID MATERIAL_ID = UUID.randomUUID();

    private Material material(MaterialStatus status) {
        return new Material(MATERIAL_ID, UUID.randomUUID(), UUID.randomUUID(), "aula.pdf",
                "courses/x/aula.pdf", "a".repeat(64), 100, "application/pdf", null, true,
                status, Instant.now());
    }

    @Test
    void scanSemTokenDeServicoRetorna401() throws Exception {
        mockMvc.perform(post("/internal/v1/materials/" + MATERIAL_ID + "/scan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verdict\":\"CLEAN\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void scanComTokenDeServicoRegistraVeredicto() throws Exception {
        when(materials.recordScan(any(UUID.class), any()))
                .thenReturn(material(MaterialStatus.VALIDATED));
        mockMvc.perform(post("/internal/v1/materials/" + MATERIAL_ID + "/scan")
                        .header("X-Service-Token", "token-de-teste")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verdict\":\"CLEAN\",\"scanner\":\"clamav\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDATED"));
    }

    @Test
    void acessoNaoExpoeStorageKeyDeMaterialEmQuarentena() throws Exception {
        when(store.findMaterialById(MATERIAL_ID))
                .thenReturn(Optional.of(material(MaterialStatus.QUARANTINED)));
        mockMvc.perform(get("/internal/v1/materials/" + MATERIAL_ID + "/access")
                        .header("X-Service-Token", "token-de-teste"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("QUARANTINED"))
                .andExpect(jsonPath("$.storageKey").doesNotExist());
    }
}

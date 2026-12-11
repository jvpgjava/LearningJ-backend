package br.org.educacao.education.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.education.material.application.port.in.MaterialUseCase;
import br.org.educacao.education.material.domain.model.Material;
import br.org.educacao.education.material.domain.model.MaterialStatus;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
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

@WebMvcTest(controllers = MaterialController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class MaterialControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    MaterialUseCase materials;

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
    private static final UUID MATERIAL_ID = UUID.randomUUID();
    private static final String CHECKSUM = "a".repeat(64);

    private Material material(MaterialStatus status) {
        return new Material(MATERIAL_ID, COURSE_ID, ACTOR, "aula.pdf",
                "courses/x/aula.pdf", CHECKSUM, 100, "application/pdf", null, true, status,
                Instant.now());
    }

    @Test
    void iniciarUploadRetorna201ComUrl() throws Exception {
        when(materials.initiateUpload(any(UUID.class), any()))
                .thenReturn(new MaterialUseCase.UploadInitiated(material(MaterialStatus.PENDING_UPLOAD),
                        "http://storage/x?token=abc", Instant.now().plusSeconds(1800)));
        mockMvc.perform(post("/api/v1/materials/uploads")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courseId\":\"" + COURSE_ID + "\",\"fileName\":\"aula.pdf\","
                                + "\"sizeBytes\":100,\"mimeType\":\"application/pdf\","
                                + "\"checksumSha256\":\"" + CHECKSUM + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uploadUrl").value("http://storage/x?token=abc"));
    }

    @Test
    void iniciarUploadSemJwtRetorna401() throws Exception {
        mockMvc.perform(post("/api/v1/materials/uploads")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void completarERevogar() throws Exception {
        when(materials.completeUpload(any(UUID.class), any(UUID.class), any()))
                .thenReturn(material(MaterialStatus.QUARANTINED));
        when(materials.revokeMaterial(any(UUID.class), any(UUID.class)))
                .thenReturn(material(MaterialStatus.REVOKED));
        mockMvc.perform(post("/api/v1/materials/" + MATERIAL_ID + "/complete")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"checksumSha256\":\"" + CHECKSUM + "\",\"sizeBytes\":100}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("QUARANTINED"));
        mockMvc.perform(post("/api/v1/materials/" + MATERIAL_ID + "/revoke")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED"));
    }

    @Test
    void downloadRedirecionaParaStorage() throws Exception {
        when(materials.requestDownload(any(UUID.class), any(UUID.class)))
                .thenReturn(new MaterialUseCase.DownloadIssued(
                        "/api/v1/materials/" + MATERIAL_ID + "/file?token=abc",
                        Instant.now().plusSeconds(900)));
        when(materials.resolveDownload(any(UUID.class), any()))
                .thenReturn("http://storage/courses/x/aula.pdf");
        mockMvc.perform(get("/api/v1/materials/" + MATERIAL_ID + "/download")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.downloadUrl").exists());
        mockMvc.perform(get("/api/v1/materials/" + MATERIAL_ID + "/file")
                        .param("token", "abc"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://storage/courses/x/aula.pdf"));
    }

    @Test
    void downloadComTokenInvalidoRetorna403() throws Exception {
        when(materials.resolveDownload(any(UUID.class), any()))
                .thenThrow(new ForbiddenException("token inválido"));
        mockMvc.perform(get("/api/v1/materials/" + MATERIAL_ID + "/file")
                        .param("token", "ruim"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("forbidden"));
    }

    @Test
    void listarMateriaisDoCurso() throws Exception {
        when(materials.listCourseMaterials(any(UUID.class), any(UUID.class)))
                .thenReturn(List.of(material(MaterialStatus.VALIDATED)));
        mockMvc.perform(get("/api/v1/creator/courses/" + COURSE_ID + "/materials")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fileName").value("aula.pdf"));
    }

    @Test
    void listarMateriaisValidadosParaAluno() throws Exception {
        when(materials.listPublishedCourseMaterials(any(UUID.class), any(UUID.class)))
                .thenReturn(List.of(material(MaterialStatus.VALIDATED)));
        mockMvc.perform(get("/api/v1/courses/" + COURSE_ID + "/materials")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fileName").value("aula.pdf"));
    }

    @Test
    void atualizarMaterial() throws Exception {
        when(materials.updateMaterial(any(UUID.class), any(UUID.class), any(), any(Boolean.class)))
                .thenReturn(material(MaterialStatus.VALIDATED));
        mockMvc.perform(patch("/api/v1/materials/" + MATERIAL_ID)
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"license\":\"CC-BY\",\"indexEligible\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDATED"));
    }
}

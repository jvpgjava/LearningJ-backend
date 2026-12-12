package br.org.educacao.knowledge.adapters;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.knowledge.adapters.in.web.v1.controller.IndexStatusController;
import br.org.educacao.knowledge.adapters.in.web.v1.controller.RetrievalController;
import br.org.educacao.knowledge.ingestion.application.port.in.IngestionUseCase;
import br.org.educacao.knowledge.ingestion.domain.model.DocumentState;
import br.org.educacao.knowledge.ingestion.domain.model.IngestionJob;
import br.org.educacao.knowledge.retrieval.application.port.in.RetrievalUseCase;
import br.org.educacao.knowledge.shared.domain.exception.ForbiddenException;
import br.org.educacao.knowledge.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.knowledge.shared.infrastructure.web.GlobalExceptionHandler;
import java.time.Instant;
import java.util.List;
import java.util.Map;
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

@WebMvcTest(controllers = {IndexStatusController.class, RetrievalController.class},
        properties = {
                "oidc.issuer-uri=http://localhost:18080/realms/learningj",
                "internal.service-token=test-service-token"})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class KnowledgeControllerTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID MATERIAL = UUID.randomUUID();
    private static final UUID COURSE = UUID.randomUUID();

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    IngestionUseCase ingestion;

    @MockitoBean
    RetrievalUseCase retrieval;

    @TestConfiguration
    static class MockJwtDecoderConfig {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }
    }

    @Test
    void indexStatusRetornaContrato() throws Exception {
        when(ingestion.indexStatus(ACTOR, MATERIAL)).thenReturn(
                new IngestionUseCase.IndexStatus(MATERIAL, COURSE, 1, "INDEXED", "INDEXED",
                        1, null, 3, "deterministic-hash-v1", Instant.now()));
        mockMvc.perform(get("/api/v1/materials/{id}/index-status", MATERIAL)
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("INDEXED"))
                .andExpect(jsonPath("$.chunkCount").value(3))
                .andExpect(jsonPath("$.modelVersion").value("deterministic-hash-v1"));
    }

    @Test
    void indexStatusSemAutenticacaoEh401() throws Exception {
        mockMvc.perform(get("/api/v1/materials/{id}/index-status", MATERIAL))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void reindexRetorna202ComLocation() throws Exception {
        Instant now = Instant.now();
        when(ingestion.reindex(ACTOR, MATERIAL)).thenReturn(new IngestionJob(
                UUID.randomUUID(), MATERIAL, 1, COURSE, DocumentState.RECEIVED, 0, null,
                now, now));
        mockMvc.perform(post("/api/v1/creator/materials/{id}/reindex", MATERIAL)
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location",
                        "/api/v1/materials/" + MATERIAL + "/index-status"))
                .andExpect(jsonPath("$.status").value("RECEIVED"));
    }

    @Test
    void retrievalInternoExigeTokenDeServico() throws Exception {
        String body = "{\"actorId\":\"" + ACTOR + "\",\"courseId\":\"" + COURSE
                + "\",\"query\":\"fotossíntese\",\"topK\":5}";
        mockMvc.perform(post("/internal/v1/retrieval")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        when(retrieval.retrieve(eq(ACTOR), eq(COURSE), eq(null), eq(null),
                eq("fotossíntese"), eq(5)))
                .thenReturn(new RetrievalUseCase.RetrievalResult(COURSE, List.of(
                        new RetrievalUseCase.RetrievedChunk(UUID.randomUUID(), MATERIAL, 1,
                                COURSE, "seção: Um", "texto", 0.9))));
        mockMvc.perform(post("/internal/v1/retrieval")
                        .header("X-Service-Token", "test-service-token")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chunks[0].locator").value("seção: Um"))
                .andExpect(jsonPath("$.chunks[0].score").value(0.9));
    }

    @Test
    void retrievalSemAcessoEh403ProblemDetails() throws Exception {
        when(retrieval.retrieve(any(), any(), any(), any(), any(), eq(5)))
                .thenThrow(new ForbiddenException("sem acesso"));
        String body = "{\"actorId\":\"" + ACTOR + "\",\"courseId\":\"" + COURSE
                + "\",\"query\":\"x\",\"topK\":5}";
        mockMvc.perform(post("/internal/v1/retrieval")
                        .header("X-Service-Token", "test-service-token")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("forbidden"));
    }

    @Test
    void metricasInternas() throws Exception {
        when(ingestion.metrics()).thenReturn(new IngestionUseCase.IngestionMetrics(
                Map.of("INDEXED", 2L), 2, 0, null));
        mockMvc.perform(get("/internal/v1/ingestion/metrics")
                        .header("X-Service-Token", "test-service-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.indexedDocuments").value(2));
    }
}

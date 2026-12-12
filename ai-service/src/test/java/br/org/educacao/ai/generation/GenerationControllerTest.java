package br.org.educacao.ai.generation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.ai.adapters.in.web.v1.controller.GenerationController;
import br.org.educacao.ai.generation.application.usecase.CodeArenaService;
import br.org.educacao.ai.generation.application.usecase.GenerationService;
import br.org.educacao.ai.generation.domain.model.GenerationJob;
import br.org.educacao.ai.generation.domain.model.GenerationKind;
import br.org.educacao.ai.generation.domain.model.JobStatus;
import br.org.educacao.ai.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.ai.shared.infrastructure.web.GlobalExceptionHandler;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = GenerationController.class, properties = {
        "oidc.issuer-uri=http://localhost:18080/realms/learningj",
        "internal.service-token=test-token"})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class GenerationControllerTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID JOB = UUID.randomUUID();

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    GenerationService generations;

    @MockitoBean
    CodeArenaService arena;

    @MockitoBean
    JwtDecoder jwtDecoder;

    private GenerationJob job(JobStatus status) {
        Instant now = Instant.now();
        return new GenerationJob(JOB, ACTOR, GenerationKind.QUIZ, status, "frações", null, null,
                "generation-v1", "offline-structured", "none", true,
                "{\"title\":\"Q\",\"questions\":[]}", "[{\"correctIndex\":0}]", null,
                null, "hash", null, null, null, now, now);
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor auth() {
        return jwt().jwt(jwt -> jwt.subject(ACTOR.toString()));
    }

    @Test
    void criaJob202SemConteudoNaResposta() throws Exception {
        when(generations.create(eq(ACTOR), any())).thenReturn(job(JobStatus.QUEUED));
        mockMvc.perform(post("/api/v1/ai/generations").with(auth())
                        .header("Idempotency-Key", "k1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"kind\":\"QUIZ\",\"topic\":\"frações\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.content").doesNotExist())
                .andExpect(jsonPath("$.answerKey").doesNotExist());
    }

    @Test
    void detalheTrazConteudoEGabaritoParaODono() throws Exception {
        when(generations.get(ACTOR, JOB)).thenReturn(job(JobStatus.PENDING_REVIEW));
        mockMvc.perform(get("/api/v1/ai/generations/" + JOB).with(auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.title").value("Q"))
                .andExpect(jsonPath("$.answerKey[0].correctIndex").value(0));
    }

    @Test
    void listaRevisaoImportacaoEDicas() throws Exception {
        when(generations.list(ACTOR, 20)).thenReturn(List.of(job(JobStatus.PENDING_REVIEW)));
        when(generations.review(ACTOR, JOB, true)).thenReturn(job(JobStatus.APPROVED));
        when(generations.importDraft(ACTOR, JOB)).thenReturn(job(JobStatus.IMPORTED));
        when(arena.hint(eq(ACTOR), any(), eq(1), any())).thenReturn(
                new CodeArenaService.ArenaResult("offline-structured", "none", true,
                        "{\"hint\":\"pense\",\"level\":1}"));
        mockMvc.perform(get("/api/v1/ai/generations").with(auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].content").doesNotExist());
        mockMvc.perform(post("/api/v1/ai/generations/" + JOB + "/review").with(auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approve\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        mockMvc.perform(post("/api/v1/ai/generations/" + JOB + "/import").with(auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IMPORTED"));
        mockMvc.perform(post("/api/v1/ai/code-arena/hints").with(auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"statement\":\"some pares\",\"level\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fallback").value(true))
                .andExpect(jsonPath("$.content.hint").value("pense"));
    }

    @Test
    void semAutenticacaoEh401EValidacaoEh400() throws Exception {
        mockMvc.perform(get("/api/v1/ai/generations/" + JOB))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/ai/generations").with(auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"kind\":\"QUIZ\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation_failed"));
    }
}

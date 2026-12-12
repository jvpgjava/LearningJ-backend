package br.org.educacao.education.challenge;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.education.adapters.in.web.v1.controller.ChallengeController;
import br.org.educacao.education.adapters.in.web.v1.controller.InternalChallengeController;
import br.org.educacao.education.challenge.application.usecase.ChallengeService;
import br.org.educacao.education.challenge.domain.model.Challenge;
import br.org.educacao.education.challenge.domain.model.ChallengeVersion;
import br.org.educacao.education.challenge.domain.model.ImportedDraft;
import br.org.educacao.education.challenge.domain.model.RunnerJob;
import br.org.educacao.education.challenge.domain.model.Submission;
import br.org.educacao.education.shared.domain.exception.UnavailableException;
import br.org.educacao.education.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.education.shared.infrastructure.web.GlobalExceptionHandler;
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

@WebMvcTest(controllers = {ChallengeController.class, InternalChallengeController.class},
        properties = {
                "oidc.issuer-uri=http://localhost:18080/realms/learningj",
                "internal.service-token=test-token"})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class ChallengeControllerTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID CHALLENGE = UUID.randomUUID();

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ChallengeService challenges;

    @MockitoBean
    JwtDecoder jwtDecoder;

    private ChallengeService.ChallengeView view(String status) {
        Instant now = Instant.now();
        Challenge challenge = new Challenge(CHALLENGE, ACTOR, status, 1,
                "PUBLISHED".equals(status) ? 1 : null, "NOT_VALIDATED", null, null, null,
                now, now);
        ChallengeVersion version = new ChallengeVersion(UUID.randomUUID(), CHALLENGE, 1,
                "Soma dos pares", "EASY", "[\"arrays\"]", "[\"laço\"]", "Some pares.",
                "[\"n<=10\"]", "n", "soma", "[{\"input\":\"1\",\"output\":\"0\"}]",
                "{\"JAVA\":\"class Main {}\"}",
                "{\"language\":\"JAVA\",\"code\":\"solucao-secreta\"}",
                "[{\"name\":\"ex\",\"input\":\"1\",\"expectedOutput\":\"0\"}]",
                "[{\"name\":\"oculto\",\"input\":\"2\",\"expectedOutput\":\"2\"}]",
                "O(n)", "[\"dica um\"]", "original", 2000, 256, 65536, ACTOR, now);
        return new ChallengeService.ChallengeView(challenge, version);
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor auth() {
        return jwt().jwt(jwt -> jwt.subject(ACTOR.toString()));
    }

    @Test
    void dtoPublicoNaoVazaOcultosNemSolucao() throws Exception {
        when(challenges.getPublished(CHALLENGE)).thenReturn(view("PUBLISHED"));
        when(challenges.listPublished(20)).thenReturn(List.of(view("PUBLISHED")));
        mockMvc.perform(get("/api/v1/challenges/" + CHALLENGE).with(auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Soma dos pares"))
                .andExpect(jsonPath("$.hiddenTests").doesNotExist())
                .andExpect(jsonPath("$.referenceSolution").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("solucao-secreta"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("oculto"))));
        mockMvc.perform(get("/api/v1/challenges").with(auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].executionEnabled").value(false));
    }

    @Test
    void gestaoRevisaoEDica() throws Exception {
        when(challenges.create(eq(ACTOR), any(), any(), any(), any())).thenReturn(view("DRAFT"));
        when(challenges.getForManage(ACTOR, CHALLENGE)).thenReturn(view("DRAFT"));
        when(challenges.hint(ACTOR, CHALLENGE, 1)).thenReturn("dica um");
        mockMvc.perform(post("/api/v1/creator/challenges").with(auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":{\"title\":\"x\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content.hiddenTests[0].name").value("oculto"));
        mockMvc.perform(get("/api/v1/creator/challenges/" + CHALLENGE).with(auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validationStatus").value("NOT_VALIDATED"));
        mockMvc.perform(get("/api/v1/challenges/" + CHALLENGE + "/hints/1").with(auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hint").value("dica um"));
    }

    @Test
    void submissaoBloqueadaRetorna503ComCode() throws Exception {
        when(challenges.submit(eq(ACTOR), eq(CHALLENGE), any(), any(), any()))
                .thenThrow(new UnavailableException("challenge_execution_disabled",
                        "desabilitado"));
        mockMvc.perform(post("/api/v1/challenges/" + CHALLENGE + "/submissions").with(auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"JAVA\",\"code\":\"class Main {}\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("challenge_execution_disabled"));
    }

    @Test
    void internoExigeTokenEImportaRascunho() throws Exception {
        UUID draftId = UUID.randomUUID();
        when(challenges.importAiDraft(any(), any(), eq("QUIZ"), any(), any()))
                .thenReturn(new ImportedDraft(draftId, ACTOR, UUID.randomUUID(), "QUIZ",
                        "{\"title\":\"Q\"}", null, "DRAFT", null, Instant.now()));
        String body = "{\"actorId\":\"" + ACTOR + "\",\"generationJobId\":\""
                + UUID.randomUUID() + "\",\"kind\":\"QUIZ\","
                + "\"content\":{\"title\":\"Q\"}}";
        mockMvc.perform(post("/internal/v1/ai-drafts/import")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/internal/v1/ai-drafts/import")
                        .header("X-Service-Token", "test-token")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedId").value(draftId.toString()))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void payloadEResultadoDoRunner() throws Exception {
        UUID jobRef = UUID.randomUUID();
        Instant now = Instant.now();
        RunnerJob job = new RunnerJob(jobRef, "SUBMISSION", CHALLENGE, 1, UUID.randomUUID(),
                "CLAIMED", null, now.plusSeconds(600), now, now);
        when(challenges.claimRunnerJob(jobRef)).thenReturn(
                new ChallengeService.RunnerPayload(job, "JAVA", "class Main {}",
                        view("PUBLISHED").version()));
        when(challenges.recordRunnerResult(eq(jobRef), any())).thenReturn(
                new RunnerJob(jobRef, "SUBMISSION", CHALLENGE, 1, job.submissionId(),
                        "COMPLETED", "hash", job.expiresAt(), now, now));
        mockMvc.perform(post("/internal/v1/runner/jobs/" + jobRef + "/payload")
                        .header("X-Service-Token", "test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tests[1].hidden").value(true))
                .andExpect(jsonPath("$.limits.timeLimitMs").value(2000));
        mockMvc.perform(post("/internal/v1/runner/jobs/" + jobRef + "/result")
                        .header("X-Service-Token", "test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verdict\":\"ACCEPTED\",\"stdout\":\"0\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void submissaoPropriaSemResultadosOcultos() throws Exception {
        UUID submissionId = UUID.randomUUID();
        Instant now = Instant.now();
        Submission submission = new Submission(submissionId, CHALLENGE, 1, ACTOR, "JAVA",
                "class Main {}", "COMPLETED", "ACCEPTED", "0", "", 10L, 512L,
                "[{\"name\":\"ex\",\"passed\":true,\"hidden\":false},"
                        + "{\"name\":\"oculto\",\"passed\":true,\"hidden\":true}]",
                null, "hash", now, now);
        when(challenges.getSubmission(ACTOR, submissionId)).thenReturn(submission);
        mockMvc.perform(get("/api/v1/submissions/" + submissionId).with(auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicTestResults[0].name").value("ex"))
                .andExpect(jsonPath("$.hiddenTestsPassed").value(1))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("oculto"))));
    }
}

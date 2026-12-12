package br.org.educacao.ai.adapters;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.ai.adapters.in.web.v1.controller.AdminPolicyController;
import br.org.educacao.ai.adapters.in.web.v1.controller.ConversationController;
import br.org.educacao.ai.quota.application.usecase.QuotaService;
import br.org.educacao.ai.quota.domain.model.QuotaPolicy;
import br.org.educacao.ai.shared.domain.exception.ForbiddenException;
import br.org.educacao.ai.shared.domain.exception.QuotaExceededException;
import br.org.educacao.ai.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.ai.shared.infrastructure.web.GlobalExceptionHandler;
import br.org.educacao.ai.tutor.application.port.in.TutorUseCase;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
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
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest(controllers = {ConversationController.class, AdminPolicyController.class},
        properties = {
                "oidc.issuer-uri=http://localhost:18080/realms/learningj",
                "internal.service-token=test-service-token"})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class AiControllerTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID COURSE = UUID.randomUUID();
    private static final UUID CONVERSATION = UUID.randomUUID();

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    TutorUseCase tutor;

    @MockitoBean
    QuotaService quotas;

    @TestConfiguration
    static class TestBeans {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }

        @Bean(name = "aiStreamExecutor")
        Executor directExecutor() {
            return Runnable::run;
        }
    }

    private TutorUseCase.ConversationView conversation() {
        Instant now = Instant.now();
        return new TutorUseCase.ConversationView(CONVERSATION, COURSE, null, "Dúvidas",
                "ACTIVE", now, now);
    }

    @Test
    void criaConversa201() throws Exception {
        when(tutor.createConversation(eq(ACTOR), eq(COURSE), eq(null), eq("Dúvidas")))
                .thenReturn(conversation());
        mockMvc.perform(post("/api/v1/ai/conversations")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courseId\":\"" + COURSE + "\",\"title\":\"Dúvidas\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.courseId").value(COURSE.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void historicoEUsage() throws Exception {
        when(tutor.history(ACTOR, CONVERSATION, 20, null)).thenReturn(
                new TutorUseCase.HistoryPage(List.of(), null));
        mockMvc.perform(get("/api/v1/ai/conversations/{id}/messages", CONVERSATION)
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages").isArray());
        when(tutor.usage(ACTOR)).thenReturn(new TutorUseCase.UsageView(
                Instant.now(), Instant.now(), 3, 100, 900, 50000, 0,
                "offline-extractive", "none", true));
        mockMvc.perform(get("/api/v1/ai/me/usage")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fallback").value(true))
                .andExpect(jsonPath("$.tokensUsed").value(900));
    }

    @Test
    void apagaConversa204() throws Exception {
        mockMvc.perform(delete("/api/v1/ai/conversations/{id}", CONVERSATION)
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isNoContent());
    }

    @Test
    void mensagemSseComEventos() throws Exception {
        doAnswer(invocation -> {
            TutorUseCase.TutorStreamSink sink = invocation.getArgument(5);
            sink.metadata(new TutorUseCase.MetadataEvent(CONVERSATION, UUID.randomUUID(),
                    "offline-extractive", "none", true, 1, false));
            sink.delta("Resposta");
            sink.citation(new TutorUseCase.CitationView(UUID.randomUUID(),
                    UUID.randomUUID(), 1, "seção: Um", false));
            sink.done(new TutorUseCase.DoneEvent(UUID.randomUUID(), "COMPLETED", 10, 5, 0));
            return null;
        }).when(tutor).sendMessage(eq(ACTOR), eq(CONVERSATION), eq("oi?"), eq("ASK"),
                eq(null), any());
        MvcResult result = mockMvc.perform(
                        post("/api/v1/ai/conversations/{id}/messages", CONVERSATION)
                                .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                                .accept(MediaType.TEXT_EVENT_STREAM)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"content\":\"oi?\",\"action\":\"ASK\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();
        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("event:metadata")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("event:delta")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("event:citation")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("event:done")));
    }

    @Test
    void quotaExcedidaAntesDoStreamEh429() throws Exception {
        doThrow(new QuotaExceededException("orçamento"))
                .when(tutor).preflightSend(eq(ACTOR), eq(CONVERSATION), any(), any());
        mockMvc.perform(post("/api/v1/ai/conversations/{id}/messages", CONVERSATION)
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"oi?\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("quota_exceeded"));
    }

    @Test
    void listaEConsultaConversas() throws Exception {
        when(tutor.listConversations(ACTOR, 20)).thenReturn(List.of(conversation()));
        mockMvc.perform(get("/api/v1/ai/conversations")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(CONVERSATION.toString()));
        when(tutor.getConversation(ACTOR, CONVERSATION)).thenReturn(conversation());
        mockMvc.perform(get("/api/v1/ai/conversations/{id}", CONVERSATION)
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dúvidas"));
    }

    @Test
    void erroDuranteStreamViraEventoError() throws Exception {
        doThrow(new br.org.educacao.ai.shared.domain.exception.UnavailableException("fora"))
                .when(tutor).sendMessage(eq(ACTOR), eq(CONVERSATION), any(), any(), any(),
                        any());
        MvcResult result = mockMvc.perform(
                        post("/api/v1/ai/conversations/{id}/messages", CONVERSATION)
                                .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                                .accept(MediaType.TEXT_EVENT_STREAM)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"content\":\"oi?\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();
        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString("event:error")))
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString("unavailable")));
    }

    @Test
    void politicaAdmin() throws Exception {
        QuotaPolicy policy = new QuotaPolicy(50000, 100, 2, 1024, Instant.now(), ACTOR);
        when(quotas.requirePolicyAdmin(ACTOR)).thenReturn(policy);
        mockMvc.perform(get("/api/v1/admin/ai/policies")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyTokenBudget").value(50000));
        when(quotas.updatePolicy(ACTOR, 60000, 120, 3, 2048))
                .thenReturn(new QuotaPolicy(60000, 120, 3, 2048, Instant.now(), ACTOR));
        mockMvc.perform(patch("/api/v1/admin/ai/policies")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dailyTokenBudget\":60000,\"dailyRequestBudget\":120,"
                                + "\"maxConcurrentPerUser\":3,\"maxOutputTokens\":2048}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxConcurrentPerUser").value(3));
        when(quotas.requirePolicyAdmin(ACTOR))
                .thenThrow(new ForbiddenException("sem permissão"));
        mockMvc.perform(get("/api/v1/admin/ai/policies")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isForbidden());
    }
}

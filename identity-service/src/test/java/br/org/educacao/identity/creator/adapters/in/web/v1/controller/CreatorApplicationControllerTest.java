package br.org.educacao.identity.creator.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.creator.application.port.in.DecideCreatorApplicationUseCase;
import br.org.educacao.identity.creator.application.port.in.SubmitCreatorApplicationUseCase;
import br.org.educacao.identity.creator.application.port.out.CreatorApplicationRepository;
import br.org.educacao.identity.creator.domain.model.ApplicationStatus;
import br.org.educacao.identity.creator.domain.model.CreatorApplication;
import br.org.educacao.identity.profile.application.port.in.SyncProfileUseCase;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.identity.shared.infrastructure.web.GlobalExceptionHandler;
import br.org.educacao.identity.shared.infrastructure.web.ProfileGateFilter;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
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

@WebMvcTest(controllers = CreatorApplicationController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class CreatorApplicationControllerTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    @Autowired
    MockMvc mockMvc;

    @Autowired
    SubmitCreatorApplicationUseCase submit;

    @Autowired
    DecideCreatorApplicationUseCase decide;

    @Autowired
    CreatorApplicationRepository applications;

    @Autowired
    AuthorizationService authorization;

    @Autowired
    SyncProfileUseCase syncProfile;

    @TestConfiguration
    static class TestBeans {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }

        @Bean
        SyncProfileUseCase syncProfileUseCase() {
            return Mockito.mock(SyncProfileUseCase.class);
        }

        @Bean
        SubmitCreatorApplicationUseCase submitUseCase() {
            return Mockito.mock(SubmitCreatorApplicationUseCase.class);
        }

        @Bean
        DecideCreatorApplicationUseCase decideUseCase() {
            return Mockito.mock(DecideCreatorApplicationUseCase.class);
        }

        @Bean
        CreatorApplicationRepository applicationsRepository() {
            return Mockito.mock(CreatorApplicationRepository.class);
        }

        @Bean
        AuthorizationService authorizationService() {
            return Mockito.mock(AuthorizationService.class);
        }
    }

    private UserProfile actor() {
        return new UserProfile(USER_ID, "https://idp.test", "sub-1", "Ana",
                ProfileStatus.ACTIVE, 1);
    }

    private CreatorApplication application() {
        return new CreatorApplication(UUID.randomUUID(), USER_ID, "TEACHER", "Quero ensinar",
                ScopeType.GLOBAL, null, ApplicationStatus.PENDING, null, null, NOW);
    }

    @BeforeEach
    void stubSyncProfile() {
        when(syncProfile.sync(any(), any(), any())).thenReturn(actor());
    }

    @Test
    void submitRetorna201() throws Exception {
        when(submit.submit(any(), any(), any(), any(), any())).thenReturn(application());

        mockMvc.perform(post("/api/v1/creator-applications").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestedRole\":\"TEACHER\",\"justification\":\"Quero ensinar\","
                                + "\"scopeType\":\"GLOBAL\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.requestedRole").value("TEACHER"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void submitInvalidoRetorna400() throws Exception {
        mockMvc.perform(post("/api/v1/creator-applications").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestedRole\":\"TEACHER\",\"justification\":\"\","
                                + "\"scopeType\":\"GLOBAL\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listaPropriosPedidos() throws Exception {
        when(applications.findByUserId(USER_ID)).thenReturn(List.of(application()));

        mockMvc.perform(get("/api/v1/creator-applications").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].requestedRole").value("TEACHER"));
    }

    @Test
    void filaRevisaoSemPermissaoRetorna403() throws Exception {
        when(authorization.isAllowed(USER_ID, "creator:review", "GLOBAL", null))
                .thenReturn(false);

        mockMvc.perform(get("/api/v1/creator-applications").with(jwt())
                        .param("queue", "review")
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor()))
                .andExpect(status().isForbidden());
    }

    @Test
    void filaRevisaoComPermissaoRetornaPendentes() throws Exception {
        when(authorization.isAllowed(USER_ID, "creator:review", "GLOBAL", null))
                .thenReturn(true);
        when(applications.findPending(0, 20)).thenReturn(List.of(application()));

        mockMvc.perform(get("/api/v1/creator-applications").with(jwt())
                        .param("queue", "review")
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    @Test
    void decisaoPendenteRetorna400() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/creator-applications/" + id + "/decision").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"PENDING\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void decisaoAprovadaRetornaPedido() throws Exception {
        CreatorApplication approved = application().decide(ApplicationStatus.APPROVED,
                UUID.randomUUID(), NOW);
        when(decide.decide(any(), any(), any())).thenReturn(approved);

        mockMvc.perform(post("/api/v1/creator-applications/" + approved.id() + "/decision")
                        .with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }
}

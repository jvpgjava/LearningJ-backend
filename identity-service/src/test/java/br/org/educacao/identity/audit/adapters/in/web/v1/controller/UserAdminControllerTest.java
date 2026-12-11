package br.org.educacao.identity.audit.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.audit.application.port.in.PrivacyUseCase;
import br.org.educacao.identity.audit.application.port.out.AuditRepository;
import br.org.educacao.identity.audit.domain.model.AuditEntry;
import br.org.educacao.identity.profile.application.port.in.SyncProfileUseCase;
import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.application.port.out.PageResult;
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
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = UserAdminController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class UserAdminControllerTest {

    private static final UUID ADMIN_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    @Autowired
    MockMvc mockMvc;

    @Autowired
    AuthorizationService authorization;

    @Autowired
    UserProfileRepository profiles;

    @Autowired
    AuditRepository auditRepository;

    @Autowired
    PrivacyUseCase privacy;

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
        AuthorizationService authorizationService() {
            return Mockito.mock(AuthorizationService.class);
        }

        @Bean
        UserProfileRepository profilesRepository() {
            return Mockito.mock(UserProfileRepository.class);
        }

        @Bean
        AuditRepository auditRepository() {
            return Mockito.mock(AuditRepository.class);
        }

        @Bean
        PrivacyUseCase privacyUseCase() {
            return Mockito.mock(PrivacyUseCase.class);
        }
    }

    private UserProfile admin() {
        return new UserProfile(ADMIN_ID, "https://idp.test", "sub-admin", "Admin",
                ProfileStatus.ACTIVE, 1);
    }

    private UserProfile user() {
        return new UserProfile(UUID.randomUUID(), "https://idp.test", "sub-1", "Ana",
                ProfileStatus.ACTIVE, 2);
    }

    @BeforeEach
    void stubSyncProfile() {
        when(syncProfile.sync(any(), any(), any())).thenReturn(admin());
    }

    @Test
    void listaUsuariosRetornaPagina() throws Exception {
        when(profiles.findPage(any(), any(int.class), any(int.class), any()))
                .thenReturn(new PageResult<>(List.of(user()), 1, 0, 20));

        mockMvc.perform(get("/api/v1/admin/users").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].displayName").value("Ana"))
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void listaUsuariosComStatusInvalidoRetorna400() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users").with(jwt())
                        .param("status", "INEXISTENTE")
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, admin()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void suspenderRetornaPerfil() throws Exception {
        UserProfile suspended = new UserProfile(user().id(), "https://idp.test", "sub-1", "Ana",
                ProfileStatus.SUSPENDED, 2);
        when(privacy.suspend(any(), any())).thenReturn(suspended);

        mockMvc.perform(post("/api/v1/admin/users/" + user().id() + "/suspend").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));
    }

    @Test
    void reativarRetornaPerfil() throws Exception {
        when(privacy.reactivate(any(), any())).thenReturn(user());

        mockMvc.perform(post("/api/v1/admin/users/" + user().id() + "/unsuspend").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void excluirRetorna202() throws Exception {
        mockMvc.perform(post("/api/v1/admin/users/" + user().id() + "/erase").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, admin()))
                .andExpect(status().isAccepted());
    }

    @Test
    void listaAuditoriaRetornaPagina() throws Exception {
        AuditEntry entry = new AuditEntry(UUID.randomUUID(), ADMIN_ID, "grant.create",
                "grant", UUID.randomUUID(), "role=TEACHER", NOW);
        when(auditRepository.findPage(any(), any(), any(int.class), any(int.class)))
                .thenReturn(new PageResult<>(List.of(entry), 1, 0, 20));

        mockMvc.perform(get("/api/v1/admin/audit").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].action").value("grant.create"));
    }
}

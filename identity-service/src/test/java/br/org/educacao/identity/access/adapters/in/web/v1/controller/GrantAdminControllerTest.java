package br.org.educacao.identity.access.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.access.application.port.in.GrantRoleUseCase;
import br.org.educacao.identity.access.application.port.in.RevokeGrantUseCase;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.profile.application.port.in.SyncProfileUseCase;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.domain.exception.ForbiddenException;
import br.org.educacao.identity.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.identity.shared.infrastructure.web.GlobalExceptionHandler;
import br.org.educacao.identity.shared.infrastructure.web.ProfileGateFilter;
import java.time.Instant;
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

@WebMvcTest(controllers = GrantAdminController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class GrantAdminControllerTest {

    private static final UUID GRANTOR_ID = UUID.randomUUID();
    private static final UUID TARGET_ID = UUID.randomUUID();

    @Autowired
    MockMvc mockMvc;

    @Autowired
    GrantRoleUseCase grantRole;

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
        GrantRoleUseCase grantRoleUseCase() {
            return Mockito.mock(GrantRoleUseCase.class);
        }

        @Bean
        RevokeGrantUseCase revokeGrantUseCase() {
            return Mockito.mock(RevokeGrantUseCase.class);
        }

        @Bean
        SyncProfileUseCase syncProfileUseCase() {
            return Mockito.mock(SyncProfileUseCase.class);
        }

        @Bean
        AuthorizationService authorizationService() {
            return Mockito.mock(AuthorizationService.class);
        }
    }

    @BeforeEach
    void stubSyncProfile() {
        Mockito.reset(authorization, grantRole);
        when(syncProfile.sync(any(), any(), any())).thenReturn(grantor());
    }

    private UserProfile grantor() {
        return new UserProfile(GRANTOR_ID, "https://idp.test", "sub-admin", "Admin",
                ProfileStatus.ACTIVE);
    }

    @Test
    void atribuicaoRetorna201() throws Exception {
        Grant grant = new Grant(UUID.randomUUID(), TARGET_ID, "TEACHER", ScopeType.GLOBAL, null,
                Instant.now(), null, null, GRANTOR_ID);
        doReturn(grant).when(grantRole).assign(any(), any(), any(), any(), any(), any(), any());
        String body = "{\"userId\":\"" + TARGET_ID + "\",\"roleCode\":\"TEACHER\",\"scopeType\":\"GLOBAL\"}";
        mockMvc.perform(post("/api/v1/admin/grants").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, grantor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roleCode").value("TEACHER"));
    }

    @Test
    void delegacaoNegadaRetorna403() throws Exception {
        doThrow(new ForbiddenException("delegação não permitida")).when(grantRole)
                .assign(any(), any(), any(), any(), any(), any(), any());
        String body = "{\"userId\":\"" + TARGET_ID + "\",\"roleCode\":\"ADMIN\",\"scopeType\":\"GLOBAL\"}";
        mockMvc.perform(post("/api/v1/admin/grants").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, grantor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("forbidden"));
    }

    @Test
    void semRoleAssignGlobalRetorna403AntesDoServico() throws Exception {
        doThrow(new ForbiddenException("sem permissão para role:assign")).when(authorization)
                .require(any(), any(), any(), any());
        String body = "{\"userId\":\"" + TARGET_ID + "\",\"roleCode\":\"TEACHER\",\"scopeType\":\"GLOBAL\"}";
        mockMvc.perform(post("/api/v1/admin/grants").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, grantor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("forbidden"));
        Mockito.verifyNoInteractions(grantRole);
    }

    @Test
    void revogacaoRetorna204() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/grants/" + UUID.randomUUID()).with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, grantor()))
                .andExpect(status().isNoContent());
    }
}

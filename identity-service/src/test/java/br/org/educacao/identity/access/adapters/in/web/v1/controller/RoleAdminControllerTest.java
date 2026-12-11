package br.org.educacao.identity.access.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.access.application.port.in.RoleAdminUseCase;
import br.org.educacao.identity.access.domain.model.Role;
import br.org.educacao.identity.profile.application.port.in.SyncProfileUseCase;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.domain.exception.ForbiddenException;
import br.org.educacao.identity.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.identity.shared.infrastructure.web.GlobalExceptionHandler;
import br.org.educacao.identity.shared.infrastructure.web.ProfileGateFilter;
import java.util.List;
import java.util.Set;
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

@WebMvcTest(controllers = RoleAdminController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class RoleAdminControllerTest {

    private static final UUID USER_ID = UUID.randomUUID();

    @Autowired
    MockMvc mockMvc;

    @Autowired
    RoleAdminUseCase roleAdmin;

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
        RoleAdminUseCase roleAdminUseCase() {
            return Mockito.mock(RoleAdminUseCase.class);
        }

        @Bean
        AuthorizationService authorizationService() {
            return Mockito.mock(AuthorizationService.class);
        }
    }

    private UserProfile actor() {
        return new UserProfile(USER_ID, "https://idp.test", "sub-admin", "Admin",
                ProfileStatus.ACTIVE, 1);
    }

    private Role role() {
        return new Role("TEACHER", "Professor", 30, Set.of("course:edit"));
    }

    @BeforeEach
    void stubSyncProfile() {
        when(syncProfile.sync(any(), any(), any())).thenReturn(actor());
    }

    @Test
    void listaRolesRetorna200() throws Exception {
        when(roleAdmin.list()).thenReturn(List.of(role()));

        mockMvc.perform(get("/api/v1/admin/roles").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("TEACHER"));
    }

    @Test
    void listaRolesSemPermissaoRetorna403() throws Exception {
        doThrow(new ForbiddenException("sem permissão")).when(authorization)
                .require(USER_ID, "role:assign", "GLOBAL", null);

        mockMvc.perform(get("/api/v1/admin/roles").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor()))
                .andExpect(status().isForbidden());
    }

    @Test
    void criaRoleRetorna201() throws Exception {
        when(roleAdmin.create(any(), any(), any(int.class), any())).thenReturn(role());

        mockMvc.perform(post("/api/v1/admin/roles").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"TEACHER\",\"description\":\"Professor\",\"rank\":30,"
                                + "\"permissions\":[\"course:edit\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("TEACHER"));
    }

    @Test
    void criaRoleInvalidaRetorna400() throws Exception {
        mockMvc.perform(post("/api/v1/admin/roles").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"TEACHER\",\"description\":\"Professor\",\"rank\":30,"
                                + "\"permissions\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void atualizaRoleRetorna200() throws Exception {
        when(roleAdmin.update(any(), any(), any(int.class), any())).thenReturn(role());

        mockMvc.perform(patch("/api/v1/admin/roles/TEACHER").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Professor\",\"rank\":30,"
                                + "\"permissions\":[\"course:edit\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("TEACHER"));
    }
}

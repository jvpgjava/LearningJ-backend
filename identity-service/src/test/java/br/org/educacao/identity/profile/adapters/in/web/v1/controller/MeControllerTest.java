package br.org.educacao.identity.profile.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.identity.access.application.port.in.EffectivePermissionsUseCase;
import br.org.educacao.identity.access.application.port.out.GrantRepository;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.audit.application.port.in.PrivacyUseCase;
import br.org.educacao.identity.profile.application.port.in.SyncProfileUseCase;
import br.org.educacao.identity.profile.application.port.in.UpdateProfileUseCase;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.application.port.out.RevokedTokenRepository;
import br.org.educacao.identity.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.identity.shared.infrastructure.web.GlobalExceptionHandler;
import br.org.educacao.identity.shared.infrastructure.web.ProfileGateFilter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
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

@WebMvcTest(controllers = MeController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class MeControllerTest {

    private static final UUID USER_ID = UUID.randomUUID();

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UpdateProfileUseCase updateProfile;

    @Autowired
    EffectivePermissionsUseCase effectivePermissions;

    @Autowired
    RevokedTokenRepository revokedTokens;

    @Autowired
    GrantRepository grants;

    @Autowired
    Clock clock;

    @Autowired
    SyncProfileUseCase syncProfile;

    @Autowired
    PrivacyUseCase privacy;

    @TestConfiguration
    static class TestBeans {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }

        @Bean
        UpdateProfileUseCase updateProfileUseCase() {
            return Mockito.mock(UpdateProfileUseCase.class);
        }

        @Bean
        EffectivePermissionsUseCase effectivePermissionsUseCase() {
            return Mockito.mock(EffectivePermissionsUseCase.class);
        }

        @Bean
        PrivacyUseCase privacyUseCase() {
            return Mockito.mock(PrivacyUseCase.class);
        }

        @Bean
        RevokedTokenRepository revokedTokenRepository() {
            return Mockito.mock(RevokedTokenRepository.class);
        }

        @Bean
        SyncProfileUseCase syncProfileUseCase() {
            return Mockito.mock(SyncProfileUseCase.class);
        }

        @Bean
        GrantRepository grantRepository() {
            return Mockito.mock(GrantRepository.class);
        }

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-11T12:00:00Z"), ZoneOffset.UTC);
        }
    }

    @BeforeEach
    void stubSyncProfile() {
        when(syncProfile.sync(any(), any(), any())).thenReturn(profile());
        when(grants.findByUserId(any())).thenReturn(List.of());
    }

    private UserProfile profile() {
        return new UserProfile(USER_ID, "https://idp.test", "sub-1", "Ana",
                ProfileStatus.ACTIVE, 2);
    }

    @Test
    void meRetornaPerfilDoAtor() throws Exception {
        mockMvc.perform(get("/api/v1/me").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, profile()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(USER_ID.toString()))
                .andExpect(jsonPath("$.displayName").value("Ana"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.roles").isEmpty());
    }

    @Test
    void meRetornaEmailDoClaimERolesAtivos() throws Exception {
        Instant now = Instant.parse("2026-12-11T12:00:00Z");
        Grant ativo = new Grant(UUID.randomUUID(), USER_ID, "TEACHER", ScopeType.GLOBAL, null,
                now.minusSeconds(3600), null, null, USER_ID);
        Grant expirado = new Grant(UUID.randomUUID(), USER_ID, "ADMIN", ScopeType.GLOBAL, null,
                now.minusSeconds(7200), now.minusSeconds(3600), null, USER_ID);
        when(grants.findByUserId(USER_ID)).thenReturn(List.of(ativo, expirado));
        mockMvc.perform(get("/api/v1/me")
                        .with(jwt().jwt(builder -> builder.claim("email", "ana@test.local")))
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, profile()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@test.local"))
                .andExpect(jsonPath("$.roles[0]").value("TEACHER"))
                .andExpect(jsonPath("$.roles.length()").value(1));
    }

    @Test
    void patchIgnoraCampoDesconhecido() throws Exception {
        when(updateProfile.update(USER_ID, "Ana Silva")).thenReturn(
                new UserProfile(USER_ID, "https://idp.test", "sub-1", "Ana Silva",
                        ProfileStatus.ACTIVE, 2));
        mockMvc.perform(patch("/api/v1/me").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, profile())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Ana Silva\",\"bio\":\"texto ignorado\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Ana Silva"));
    }

    @Test
    void meSemTokenRetorna401() throws Exception {
        mockMvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void patchComDisplayNameInvalidoRetorna400() throws Exception {
        mockMvc.perform(patch("/api/v1/me").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, profile())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation_failed"));
    }

    @Test
    void patchAtualizaDisplayName() throws Exception {
        when(updateProfile.update(USER_ID, "Ana Silva")).thenReturn(
                new UserProfile(USER_ID, "https://idp.test", "sub-1", "Ana Silva",
                        ProfileStatus.ACTIVE, 2));
        mockMvc.perform(patch("/api/v1/me").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, profile())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Ana Silva\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Ana Silva"));
    }

    @Test
    void permissionsRetornaPermissoesEfetivas() throws Exception {
        when(effectivePermissions.permissionsFor(USER_ID)).thenReturn(
                new EffectivePermissionsUseCase.EffectivePermissions(
                        Set.of("course:create"),
                        List.of(new EffectivePermissionsUseCase.ScopedPermissions(
                                "COURSE", UUID.randomUUID(), Set.of("course:edit")))));
        mockMvc.perform(get("/api/v1/me/permissions").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, profile()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.global[0]").value("course:create"));
    }

    @Test
    void logoutRevogaJtiDoToken() throws Exception {
        mockMvc.perform(post("/api/v1/me/logout")
                        .with(jwt().jwt(builder -> builder
                                .jti("jti-123")
                                .expiresAt(Instant.now().plusSeconds(600)))))
                .andExpect(status().isNoContent());
        verify(revokedTokens).revoke(any(), any(), any());
    }

    @Test
    void exportRetornaDadosDoUsuario() throws Exception {
        when(privacy.exportData(USER_ID)).thenReturn(
                new PrivacyUseCase.UserExport(profile(), List.of(), List.of(), List.of(),
                        List.of()));

        mockMvc.perform(get("/api/v1/me/export").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, profile()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.displayName").value("Ana"))
                .andExpect(jsonPath("$.grants").isArray());
    }

    @Test
    void deleteRetorna202() throws Exception {
        mockMvc.perform(post("/api/v1/me/delete").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, profile()))
                .andExpect(status().isAccepted());
        verify(privacy).eraseSelf(USER_ID);
    }
}

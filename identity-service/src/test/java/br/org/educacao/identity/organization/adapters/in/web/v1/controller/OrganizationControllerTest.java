package br.org.educacao.identity.organization.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.identity.invitation.application.usecase.AcceptInvitationService;
import br.org.educacao.identity.invitation.application.usecase.CreateInvitationService;
import br.org.educacao.identity.invitation.domain.model.Invitation;
import br.org.educacao.identity.organization.application.port.out.OrganizationRepository;
import br.org.educacao.identity.organization.application.usecase.CreateOrganizationService;
import br.org.educacao.identity.organization.domain.model.Membership;
import br.org.educacao.identity.organization.domain.model.MembershipStatus;
import br.org.educacao.identity.organization.domain.model.Organization;
import br.org.educacao.identity.organization.domain.model.OrganizationStatus;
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

@WebMvcTest(controllers = OrganizationController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class OrganizationControllerTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    @Autowired
    MockMvc mockMvc;

    @Autowired
    CreateOrganizationService createOrganization;

    @Autowired
    OrganizationRepository organizations;

    @Autowired
    CreateInvitationService createInvitation;

    @Autowired
    AcceptInvitationService acceptInvitation;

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
        CreateOrganizationService createOrganizationService() {
            return Mockito.mock(CreateOrganizationService.class);
        }

        @Bean
        OrganizationRepository organizationsRepository() {
            return Mockito.mock(OrganizationRepository.class);
        }

        @Bean
        CreateInvitationService createInvitationService() {
            return Mockito.mock(CreateInvitationService.class);
        }

        @Bean
        AcceptInvitationService acceptInvitationService() {
            return Mockito.mock(AcceptInvitationService.class);
        }
    }

    private UserProfile actor() {
        return new UserProfile(USER_ID, "https://idp.test", "sub-1", "Ana",
                ProfileStatus.ACTIVE, 1);
    }

    private Organization organization() {
        return new Organization(UUID.randomUUID(), "Escola Alfa", "escola-alfa",
                OrganizationStatus.ACTIVE);
    }

    @BeforeEach
    void stubSyncProfile() {
        when(syncProfile.sync(any(), any(), any())).thenReturn(actor());
    }

    @Test
    void listaOrganizacoes() throws Exception {
        when(organizations.findAll(0, 20)).thenReturn(List.of(organization()));

        mockMvc.perform(get("/api/v1/organizations").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].slug").value("escola-alfa"));
    }

    @Test
    void criaOrganizacaoRetorna201() throws Exception {
        when(createOrganization.create(any(), any(), any())).thenReturn(organization());

        mockMvc.perform(post("/api/v1/organizations").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Escola Alfa\",\"slug\":\"escola-alfa\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Escola Alfa"));
    }

    @Test
    void criaOrganizacaoComSlugInvalidoRetorna400() throws Exception {
        mockMvc.perform(post("/api/v1/organizations").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Escola Alfa\",\"slug\":\"Escola_Alfa\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void conviteRetornaTokenUmaVez() throws Exception {
        Organization org = organization();
        Invitation invitation = new Invitation(UUID.randomUUID(), org.id(), "MEMBER",
                Invitation.hashToken("token-secreto"), NOW.plusSeconds(3600), null, null,
                USER_ID);
        when(createInvitation.create(any(), any(), any()))
                .thenReturn(new CreateInvitationService.CreatedInvitation(invitation,
                        "token-secreto"));

        mockMvc.perform(post("/api/v1/organizations/" + org.id() + "/invitations").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"invitedRole\":\"MEMBER\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("token-secreto"));
    }

    @Test
    void aceitarConviteRetorna204() throws Exception {
        Membership membership = new Membership(UUID.randomUUID(), UUID.randomUUID(), USER_ID,
                "MEMBER", MembershipStatus.ACTIVE);
        when(acceptInvitation.accept(any(), any())).thenReturn(membership);

        mockMvc.perform(post("/api/v1/invitations/accept").with(jwt())
                        .requestAttr(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE, actor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"token-secreto\"}"))
                .andExpect(status().isNoContent());
    }
}

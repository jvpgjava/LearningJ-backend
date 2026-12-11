package br.org.educacao.identity.shared.infrastructure.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.profile.application.port.in.SyncProfileUseCase;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.domain.exception.AccountSuspendedException;
import jakarta.servlet.FilterChain;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class ProfileGateFilterTest {

    private static final UUID USER_ID = UUID.randomUUID();

    private JwtAuthenticationToken authentication() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .issuer("https://idp.test")
                .subject("sub-1")
                .claim("name", "Ana")
                .issuedAt(Instant.now().minusSeconds(60))
                .expiresAt(Instant.now().plusSeconds(600))
                .build();
        return new JwtAuthenticationToken(jwt, List.of());
    }

    @Test
    void perfilSincronizadoFicaDisponivelNoRequest() throws Exception {
        SyncProfileUseCase sync = mock(SyncProfileUseCase.class);
        UserProfile profile = new UserProfile(USER_ID, "https://idp.test", "sub-1", "Ana",
                ProfileStatus.ACTIVE);
        when(sync.sync(anyString(), anyString(), anyString())).thenReturn(profile);
        ProfileGateFilter filter = new ProfileGateFilter(sync);
        SecurityContextHolder.getContext().setAuthentication(authentication());
        try {
            MockHttpServletRequest request = new MockHttpServletRequest();
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);
            filter.doFilter(request, response, chain);
            assertEquals(profile, request.getAttribute(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE));
            verify(chain).doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void contaSuspensaRetorna403SemChamarController() throws Exception {
        SyncProfileUseCase sync = mock(SyncProfileUseCase.class);
        when(sync.sync(anyString(), anyString(), anyString()))
                .thenThrow(new AccountSuspendedException());
        ProfileGateFilter filter = new ProfileGateFilter(sync);
        SecurityContextHolder.getContext().setAuthentication(authentication());
        try {
            MockHttpServletRequest request = new MockHttpServletRequest();
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);
            filter.doFilter(request, response, chain);
            assertEquals(403, response.getStatus());
            assertNull(request.getAttribute(ProfileGateFilter.CURRENT_PROFILE_ATTRIBUTE));
            org.mockito.Mockito.verify(chain, org.mockito.Mockito.never())
                    .doFilter(any(), any());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void semAutenticacaoJwtPassaDireto() throws Exception {
        SyncProfileUseCase sync = mock(SyncProfileUseCase.class);
        ProfileGateFilter filter = new ProfileGateFilter(sync);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        filter.doFilter(request, response, chain);
        verify(chain).doFilter(request, response);
        org.mockito.Mockito.verifyNoInteractions(sync);
    }
}

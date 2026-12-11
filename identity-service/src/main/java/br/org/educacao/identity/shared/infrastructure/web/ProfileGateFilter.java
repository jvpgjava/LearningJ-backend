package br.org.educacao.identity.shared.infrastructure.web;

import br.org.educacao.identity.profile.application.port.in.SyncProfileUseCase;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.domain.exception.AccountDeletedException;
import br.org.educacao.identity.shared.domain.exception.AccountSuspendedException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Sincroniza o perfil no primeiro acesso autenticado e bloqueia contas
 * suspensas/excluídas antes de qualquer controller. O perfil resolvido fica
 * disponível como atributo de request para os controllers.
 */
@Component
public class ProfileGateFilter extends OncePerRequestFilter {

    public static final String CURRENT_PROFILE_ATTRIBUTE = "currentProfile";

    private final SyncProfileUseCase syncProfile;

    public ProfileGateFilter(SyncProfileUseCase syncProfile) {
        this.syncProfile = syncProfile;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            String issuer = jwtAuth.getToken().getIssuer() == null
                    ? null : jwtAuth.getToken().getIssuer().toString();
            String subject = jwtAuth.getToken().getSubject();
            String displayName = jwtAuth.getToken().getClaimAsString("name");
            if (displayName == null || displayName.isBlank()) {
                displayName = jwtAuth.getToken().getClaimAsString("preferred_username");
            }
            try {
                UserProfile profile = syncProfile.sync(issuer, subject, displayName);
                request.setAttribute(CURRENT_PROFILE_ATTRIBUTE, profile);
            } catch (AccountSuspendedException | AccountDeletedException e) {
                writeProblem(response, HttpServletResponse.SC_FORBIDDEN, "account_suspended",
                        "Conta suspensa");
                return;
            } catch (RuntimeException e) {
                writeProblem(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                        "profile_unavailable", "Perfil indisponível");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private static void writeProblem(HttpServletResponse response, int status, String code,
                                     String detail) throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.getWriter().write("{\"type\":\"about:blank\",\"title\":\""
                + detail + "\",\"status\":" + status + ",\"detail\":\"" + detail
                + "\",\"code\":\"" + code + "\"}");
    }
}

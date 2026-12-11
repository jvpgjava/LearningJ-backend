package br.org.educacao.identity.access.application.usecase;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.application.port.in.AccessCheckUseCase;
import br.org.educacao.identity.access.domain.model.AccessDecision;
import br.org.educacao.identity.access.domain.model.ScopeType;
import br.org.educacao.identity.shared.domain.exception.ForbiddenException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthorizationServiceImplTest {

    @Mock
    AccessCheckUseCase accessCheck;

    @InjectMocks
    AuthorizationServiceImpl authorization;

    @Test
    void requirePermiteQuandoDecisaoAllow() {
        UUID userId = UUID.randomUUID();
        when(accessCheck.check(userId, "course:edit", ScopeType.COURSE, null))
                .thenReturn(AccessDecision.allow("grant:x", 1, null));

        authorization.require(userId, "course:edit", "COURSE", null);
    }

    @Test
    void requireNegaQuandoDecisaoDeny() {
        UUID userId = UUID.randomUUID();
        when(accessCheck.check(userId, "course:edit", ScopeType.COURSE, null))
                .thenReturn(AccessDecision.deny("no_active_grant", 1));

        assertThrows(ForbiddenException.class,
                () -> authorization.require(userId, "course:edit", "COURSE", null));
    }

    @Test
    void isAllowedComScopeNuloUsaGlobal() {
        UUID userId = UUID.randomUUID();
        when(accessCheck.check(userId, "role:assign", ScopeType.GLOBAL, null))
                .thenReturn(AccessDecision.allow("grant:x", 1, null));

        assertTrue(authorization.isAllowed(userId, "role:assign", null, null));
    }

    @Test
    void isAllowedComScopeInvalidoRetornaFalse() {
        UUID userId = UUID.randomUUID();

        assertFalse(authorization.isAllowed(userId, "course:edit", "INEXISTENTE", null));
    }
}

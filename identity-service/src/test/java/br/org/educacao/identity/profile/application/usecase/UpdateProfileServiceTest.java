package br.org.educacao.identity.profile.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.domain.exception.AccountSuspendedException;
import br.org.educacao.identity.shared.domain.exception.NotFoundException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UpdateProfileServiceTest {

    @Mock
    UserProfileRepository profiles;

    @InjectMocks
    UpdateProfileService service;

    private UserProfile profile(ProfileStatus status) {
        return new UserProfile(UUID.randomUUID(), "https://idp.test", "sub-1", "Ana",
                status, 1);
    }

    @Test
    void updateRenomeiaPerfil() {
        UserProfile p = profile(ProfileStatus.ACTIVE);
        when(profiles.findById(p.id())).thenReturn(Optional.of(p));
        when(profiles.save(p.rename("Ana Silva"))).thenReturn(p.rename("Ana Silva"));

        assertEquals("Ana Silva", service.update(p.id(), "Ana Silva").displayName());
    }

    @Test
    void updatePerfilAusenteLancaNotFound() {
        UUID id = UUID.randomUUID();
        when(profiles.findById(id)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.update(id, "Ana"));
    }

    @Test
    void updateContaSuspensaLancaExcecao() {
        UserProfile p = profile(ProfileStatus.SUSPENDED);
        when(profiles.findById(p.id())).thenReturn(Optional.of(p));

        assertThrows(AccountSuspendedException.class, () -> service.update(p.id(), "Ana"));
    }

    @Test
    void updateDisplayNameInvalidoLancaExcecao() {
        UserProfile p = profile(ProfileStatus.ACTIVE);
        when(profiles.findById(p.id())).thenReturn(Optional.of(p));

        assertThrows(IllegalArgumentException.class, () -> service.update(p.id(), "  "));
        assertThrows(IllegalArgumentException.class, () -> service.update(p.id(), null));
        assertThrows(IllegalArgumentException.class,
                () -> service.update(p.id(), "x".repeat(121)));
    }
}

package br.org.educacao.identity.profile.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.application.port.out.OutboxPort;
import br.org.educacao.identity.shared.domain.exception.AccountSuspendedException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class SyncProfileServiceTest {

    @Mock
    UserProfileRepository profiles;

    @Mock
    OutboxPort outbox;

    private static final UUID ID = UUID.randomUUID();

    @Test
    void primeiroAcessoCriaPerfilEPublicaEvento() {
        when(profiles.findByIssuerAndSubject("https://idp.test", "sub-1"))
                .thenReturn(Optional.empty());
        when(profiles.save(any())).thenAnswer(inv -> inv.getArgument(0));
        SyncProfileService service = new SyncProfileService(profiles, outbox);

        UserProfile created = service.sync("https://idp.test", "sub-1", "João");

        assertEquals(ProfileStatus.ACTIVE, created.status());
        verify(outbox).publish(eq("identity.user.registered.v1"), eq(created.id()),
                eq("user_profile"), any(), eq(null));
    }

    @Test
    void segundoAcessoIdempotenteSemNovoEvento() {
        UserProfile existing = new UserProfile(ID, "https://idp.test", "sub-1", "João",
                ProfileStatus.ACTIVE);
        when(profiles.findByIssuerAndSubject("https://idp.test", "sub-1"))
                .thenReturn(Optional.of(existing));
        SyncProfileService service = new SyncProfileService(profiles, outbox);

        assertEquals(existing, service.sync("https://idp.test", "sub-1", "João"));
        verify(outbox, never()).publish(any(), any(), any(), any(), any());
        verify(profiles, never()).save(any());
    }

    @Test
    void nomeAlteradoAtualizaPerfil() {
        UserProfile existing = new UserProfile(ID, "https://idp.test", "sub-1", "João",
                ProfileStatus.ACTIVE);
        when(profiles.findByIssuerAndSubject("https://idp.test", "sub-1"))
                .thenReturn(Optional.of(existing));
        when(profiles.save(any())).thenAnswer(inv -> inv.getArgument(0));
        SyncProfileService service = new SyncProfileService(profiles, outbox);

        UserProfile updated = service.sync("https://idp.test", "sub-1", "João Silva");
        assertEquals("João Silva", updated.displayName());
    }

    @Test
    void contaSuspensaBloqueada() {
        UserProfile suspended = new UserProfile(ID, "https://idp.test", "sub-1", "João",
                ProfileStatus.SUSPENDED);
        when(profiles.findByIssuerAndSubject("https://idp.test", "sub-1"))
                .thenReturn(Optional.of(suspended));
        SyncProfileService service = new SyncProfileService(profiles, outbox);

        assertThrows(AccountSuspendedException.class,
                () -> service.sync("https://idp.test", "sub-1", "João"));
    }

    @Test
    void corridaNaCriacaoRelePerfilExistente() {
        UserProfile existing = new UserProfile(ID, "https://idp.test", "sub-1", "João",
                ProfileStatus.ACTIVE);
        when(profiles.findByIssuerAndSubject("https://idp.test", "sub-1"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(existing));
        when(profiles.save(any())).thenThrow(new DataIntegrityViolationException("dup"));
        SyncProfileService service = new SyncProfileService(profiles, outbox);

        assertEquals(existing, service.sync("https://idp.test", "sub-1", "João"));
        verify(outbox, never()).publish(any(), any(), any(), any(), any());
    }
}

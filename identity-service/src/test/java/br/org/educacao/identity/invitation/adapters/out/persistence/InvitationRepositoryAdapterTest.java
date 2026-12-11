package br.org.educacao.identity.invitation.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.invitation.adapters.out.persistence.entity.InvitationEntity;
import br.org.educacao.identity.invitation.adapters.out.persistence.repository.InvitationJpaRepository;
import br.org.educacao.identity.invitation.domain.model.Invitation;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InvitationRepositoryAdapterTest {

    @Mock
    InvitationJpaRepository jpa;

    @InjectMocks
    InvitationRepositoryAdapter adapter;

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    private Invitation invitation() {
        return new Invitation(UUID.randomUUID(), UUID.randomUUID(), "MEMBER",
                Invitation.hashToken("token-secreto"), NOW.plusSeconds(3600), null, null,
                UUID.randomUUID());
    }

    private InvitationEntity entity(Invitation i) {
        return new InvitationEntity(i.id(), i.organizationId(), i.invitedRole(), i.tokenHash(),
                i.expiresAt(), i.acceptedAt(), i.revokedAt(), i.createdBy());
    }

    @Test
    void findByTokenHashRetornaConvite() {
        Invitation i = invitation();
        when(jpa.findByTokenHash(i.tokenHash())).thenReturn(Optional.of(entity(i)));

        var result = adapter.findByTokenHash(i.tokenHash());

        assertTrue(result.isPresent());
        assertEquals("MEMBER", result.get().invitedRole());
    }

    @Test
    void findByTokenHashAusenteRetornaVazio() {
        when(jpa.findByTokenHash("x")).thenReturn(Optional.empty());

        assertTrue(adapter.findByTokenHash("x").isEmpty());
    }

    @Test
    void saveNovoCriaEntidade() {
        Invitation i = invitation();
        when(jpa.findById(i.id())).thenReturn(Optional.empty());
        when(jpa.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Invitation saved = adapter.save(i);

        assertEquals(i.tokenHash(), saved.tokenHash());
    }

    @Test
    void saveExistenteAtualizaAceite() {
        Invitation i = invitation();
        Invitation accepted = new Invitation(i.id(), i.organizationId(), i.invitedRole(),
                i.tokenHash(), i.expiresAt(), NOW, null, i.createdBy());
        when(jpa.findById(i.id())).thenReturn(Optional.of(entity(i)));
        when(jpa.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Invitation saved = adapter.save(accepted);

        assertEquals(NOW, saved.acceptedAt());
    }
}

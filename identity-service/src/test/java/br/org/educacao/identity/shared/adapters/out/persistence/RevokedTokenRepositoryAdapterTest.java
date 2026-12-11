package br.org.educacao.identity.shared.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.shared.adapters.out.persistence.entity.RevokedTokenEntity;
import br.org.educacao.identity.shared.adapters.out.persistence.repository.RevokedTokenJpaRepository;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RevokedTokenRepositoryAdapterTest {

    @Mock
    RevokedTokenJpaRepository jpa;

    @InjectMocks
    RevokedTokenRepositoryAdapter adapter;

    @Test
    void isRevokedComJtiNuloRetornaFalse() {
        assertFalse(adapter.isRevoked(null));
    }

    @Test
    void isRevokedDelegaAoJpa() {
        when(jpa.existsById("jti-1")).thenReturn(true);

        assertTrue(adapter.isRevoked("jti-1"));
        assertFalse(adapter.isRevoked("jti-2"));
    }

    @Test
    void revokePersisteEntidade() {
        Instant expiresAt = Instant.parse("2026-12-11T11:00:00Z");

        adapter.revoke("jti-1", "sub-1", expiresAt);

        ArgumentCaptor<RevokedTokenEntity> captor =
                ArgumentCaptor.forClass(RevokedTokenEntity.class);
        verify(jpa).save(captor.capture());
        assertEquals("jti-1", captor.getValue().getJti());
        assertEquals("sub-1", captor.getValue().getSubject());
        assertEquals(expiresAt, captor.getValue().getExpiresAt());
    }
}

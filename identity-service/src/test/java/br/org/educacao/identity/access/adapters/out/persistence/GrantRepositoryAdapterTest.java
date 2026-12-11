package br.org.educacao.identity.access.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.adapters.out.persistence.entity.GrantEntity;
import br.org.educacao.identity.access.adapters.out.persistence.entity.RoleEntity;
import br.org.educacao.identity.access.adapters.out.persistence.repository.GrantJpaRepository;
import br.org.educacao.identity.access.adapters.out.persistence.repository.RoleJpaRepository;
import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.ScopeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GrantRepositoryAdapterTest {

    @Mock
    GrantJpaRepository jpa;

    @Mock
    RoleJpaRepository roles;

    @InjectMocks
    GrantRepositoryAdapter adapter;

    private static final UUID GRANT_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID ROLE_ID = UUID.randomUUID();
    private static final UUID GRANTOR_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    private RoleEntity roleEntity() {
        return new RoleEntity(ROLE_ID, "TEACHER", "Professor", 30, Set.of("course:edit"));
    }

    private GrantEntity grantEntity() {
        return new GrantEntity(GRANT_ID, USER_ID, ROLE_ID, ScopeType.COURSE,
                UUID.randomUUID(), NOW, NOW.plusSeconds(3600), null, GRANTOR_ID);
    }

    @Test
    void findByIdRetornaGrant() {
        when(jpa.findById(GRANT_ID)).thenReturn(Optional.of(grantEntity()));
        when(roles.findAll()).thenReturn(List.of(roleEntity()));

        var result = adapter.findById(GRANT_ID);

        assertTrue(result.isPresent());
        assertEquals("TEACHER", result.get().roleCode());
        assertEquals(USER_ID, result.get().userId());
    }

    @Test
    void findByIdAusenteRetornaVazio() {
        when(jpa.findById(GRANT_ID)).thenReturn(Optional.empty());

        assertTrue(adapter.findById(GRANT_ID).isEmpty());
    }

    @Test
    void findByIdComRoleDesconhecidaLancaExcecao() {
        when(jpa.findById(GRANT_ID)).thenReturn(Optional.of(grantEntity()));
        when(roles.findAll()).thenReturn(List.of());

        assertThrows(IllegalStateException.class, () -> adapter.findById(GRANT_ID));
    }

    @Test
    void findByUserIdMapeiaLista() {
        when(jpa.findByUserId(USER_ID)).thenReturn(List.of(grantEntity()));
        when(roles.findAll()).thenReturn(List.of(roleEntity()));

        var result = adapter.findByUserId(USER_ID);

        assertEquals(1, result.size());
        assertEquals("TEACHER", result.get(0).roleCode());
    }

    @Test
    void findActiveRetornaGrant() {
        when(jpa.findActive(USER_ID, "TEACHER", ScopeType.COURSE, null))
                .thenReturn(Optional.of(grantEntity()));
        when(roles.findAll()).thenReturn(List.of(roleEntity()));

        assertTrue(adapter.findActive(USER_ID, "TEACHER", ScopeType.COURSE, null).isPresent());
    }

    @Test
    void saveNovoCriaEntidade() {
        Grant grant = new Grant(GRANT_ID, USER_ID, "TEACHER", ScopeType.GLOBAL, null,
                NOW, null, null, GRANTOR_ID);
        when(roles.findByCode("TEACHER")).thenReturn(Optional.of(roleEntity()));
        when(roles.findAll()).thenReturn(List.of(roleEntity()));
        when(jpa.findById(GRANT_ID)).thenReturn(Optional.empty());
        when(jpa.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Grant saved = adapter.save(grant);

        assertEquals("TEACHER", saved.roleCode());
        verify(jpa).save(any(GrantEntity.class));
    }

    @Test
    void saveExistenteAtualizaRevogacao() {
        GrantEntity existing = grantEntity();
        Grant revoked = new Grant(GRANT_ID, USER_ID, "TEACHER", ScopeType.COURSE,
                existing.getScopeId(), NOW, NOW.plusSeconds(3600), NOW.plusSeconds(60), GRANTOR_ID);
        when(roles.findByCode("TEACHER")).thenReturn(Optional.of(roleEntity()));
        when(roles.findAll()).thenReturn(List.of(roleEntity()));
        when(jpa.findById(GRANT_ID)).thenReturn(Optional.of(existing));
        when(jpa.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Grant saved = adapter.save(revoked);

        assertEquals(NOW.plusSeconds(60), saved.revokedAt());
    }

    @Test
    void saveComRoleDesconhecidaLancaExcecao() {
        Grant grant = new Grant(GRANT_ID, USER_ID, "DESCONHECIDA", ScopeType.GLOBAL, null,
                NOW, null, null, GRANTOR_ID);
        when(roles.findByCode("DESCONHECIDA")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> adapter.save(grant));
    }
}

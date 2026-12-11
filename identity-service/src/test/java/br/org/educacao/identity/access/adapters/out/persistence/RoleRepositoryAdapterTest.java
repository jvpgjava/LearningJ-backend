package br.org.educacao.identity.access.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.adapters.out.persistence.entity.RoleEntity;
import br.org.educacao.identity.access.adapters.out.persistence.repository.RoleJpaRepository;
import br.org.educacao.identity.access.domain.model.Role;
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
class RoleRepositoryAdapterTest {

    @Mock
    RoleJpaRepository jpa;

    @InjectMocks
    RoleRepositoryAdapter adapter;

    private RoleEntity entity() {
        return new RoleEntity(UUID.randomUUID(), "TEACHER", "Professor", 30, Set.of("course:edit"));
    }

    @Test
    void findByCodeRetornaRole() {
        when(jpa.findByCode("TEACHER")).thenReturn(Optional.of(entity()));

        var result = adapter.findByCode("TEACHER");

        assertTrue(result.isPresent());
        assertEquals(30, result.get().rank());
        assertEquals(Set.of("course:edit"), result.get().permissions());
    }

    @Test
    void findByCodeAusenteRetornaVazio() {
        when(jpa.findByCode("X")).thenReturn(Optional.empty());

        assertTrue(adapter.findByCode("X").isEmpty());
    }

    @Test
    void findAllMapeiaLista() {
        when(jpa.findAll()).thenReturn(List.of(entity(), entity()));

        assertEquals(2, adapter.findAll().size());
    }

    @Test
    void saveNovoCriaEntidade() {
        Role role = new Role("TEACHER", "Professor", 30, Set.of("course:edit"));
        when(jpa.findByCode("TEACHER")).thenReturn(Optional.empty());
        when(jpa.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Role saved = adapter.save(role);

        assertEquals("TEACHER", saved.code());
        verify(jpa).save(any(RoleEntity.class));
    }

    @Test
    void saveExistenteAtualizaCampos() {
        RoleEntity existing = entity();
        Role role = new Role("TEACHER", "Professor atualizado", 40, Set.of("course:publish"));
        when(jpa.findByCode("TEACHER")).thenReturn(Optional.of(existing));
        when(jpa.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Role saved = adapter.save(role);

        assertEquals("Professor atualizado", saved.description());
        assertEquals(40, saved.rank());
        assertEquals(Set.of("course:publish"), saved.permissions());
    }
}

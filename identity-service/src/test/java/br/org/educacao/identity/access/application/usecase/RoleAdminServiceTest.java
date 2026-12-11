package br.org.educacao.identity.access.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.application.port.out.RoleRepository;
import br.org.educacao.identity.access.domain.model.Role;
import br.org.educacao.identity.shared.domain.exception.ConflictException;
import br.org.educacao.identity.shared.domain.exception.NotFoundException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RoleAdminServiceTest {

    @Mock
    RoleRepository roles;

    @InjectMocks
    RoleAdminService service;

    private Role role() {
        return new Role("TEACHER", "Professor", 30, Set.of("course:edit"));
    }

    @Test
    void listRetornaRoles() {
        when(roles.findAll()).thenReturn(List.of(role()));

        assertEquals(1, service.list().size());
    }

    @Test
    void createSalvaNovaRole() {
        when(roles.findByCode("TEACHER")).thenReturn(Optional.empty());
        when(roles.save(role())).thenReturn(role());

        Role created = service.create("TEACHER", "Professor", 30, Set.of("course:edit"));

        assertEquals("TEACHER", created.code());
    }

    @Test
    void createDuplicadaLancaConflict() {
        when(roles.findByCode("TEACHER")).thenReturn(Optional.of(role()));

        assertThrows(ConflictException.class,
                () -> service.create("TEACHER", "Professor", 30, Set.of("course:edit")));
    }

    @Test
    void updateSalvaRoleExistente() {
        when(roles.findByCode("TEACHER")).thenReturn(Optional.of(role()));
        when(roles.save(role())).thenReturn(role());

        Role updated = service.update("TEACHER", "Professor", 30, Set.of("course:edit"));

        assertEquals("TEACHER", updated.code());
    }

    @Test
    void updateAusenteLancaNotFound() {
        when(roles.findByCode("X")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> service.update("X", "d", 10, Set.of()));
    }
}

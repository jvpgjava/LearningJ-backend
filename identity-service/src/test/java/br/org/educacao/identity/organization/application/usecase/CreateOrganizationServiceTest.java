package br.org.educacao.identity.organization.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.organization.application.port.out.MembershipRepository;
import br.org.educacao.identity.organization.application.port.out.OrganizationRepository;
import br.org.educacao.identity.organization.domain.model.MembershipStatus;
import br.org.educacao.identity.organization.domain.model.Organization;
import br.org.educacao.identity.organization.domain.model.OrganizationStatus;
import br.org.educacao.identity.shared.domain.exception.ConflictException;
import br.org.educacao.identity.shared.domain.exception.ForbiddenException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CreateOrganizationServiceTest {

    @Mock
    OrganizationRepository organizations;

    @Mock
    MembershipRepository memberships;

    @Mock
    AuthorizationService authorization;

    @InjectMocks
    CreateOrganizationService service;

    @Test
    void createSalvaOrganizacaoECriaMembershipAdmin() {
        UUID creatorId = UUID.randomUUID();
        when(organizations.findBySlug("escola-alfa")).thenReturn(Optional.empty());
        when(organizations.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Organization created = service.create(creatorId, "Escola Alfa", "escola-alfa");

        assertEquals("escola-alfa", created.slug());
        assertEquals(OrganizationStatus.ACTIVE, created.status());
        verify(authorization).require(creatorId, "organization:create", "GLOBAL", null);
        verify(memberships).save(any());
    }

    @Test
    void createSemPermissaoLancaForbidden() {
        UUID creatorId = UUID.randomUUID();
        org.mockito.Mockito.doThrow(new ForbiddenException("sem permissão"))
                .when(authorization).require(creatorId, "organization:create", "GLOBAL", null);

        assertThrows(ForbiddenException.class,
                () -> service.create(creatorId, "Escola Alfa", "escola-alfa"));
    }

    @Test
    void createSlugDuplicadoLancaConflict() {
        UUID creatorId = UUID.randomUUID();
        Organization existing = new Organization(UUID.randomUUID(), "Escola Alfa",
                "escola-alfa", OrganizationStatus.ACTIVE);
        when(organizations.findBySlug("escola-alfa")).thenReturn(Optional.of(existing));

        assertThrows(ConflictException.class,
                () -> service.create(creatorId, "Escola Alfa", "escola-alfa"));
    }
}

package br.org.educacao.identity.organization.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.organization.adapters.out.persistence.entity.OrganizationEntity;
import br.org.educacao.identity.organization.adapters.out.persistence.repository.OrganizationJpaRepository;
import br.org.educacao.identity.organization.domain.model.Organization;
import br.org.educacao.identity.organization.domain.model.OrganizationStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrganizationRepositoryAdapterTest {

    @Mock
    OrganizationJpaRepository jpa;

    @InjectMocks
    OrganizationRepositoryAdapter adapter;

    private Organization organization() {
        return new Organization(UUID.randomUUID(), "Escola Alfa", "escola-alfa",
                OrganizationStatus.ACTIVE);
    }

    private OrganizationEntity entity(Organization o) {
        return new OrganizationEntity(o.id(), o.name(), o.slug(), o.status());
    }

    @Test
    void findByIdRetornaOrganizacao() {
        Organization o = organization();
        when(jpa.findById(o.id())).thenReturn(Optional.of(entity(o)));

        var result = adapter.findById(o.id());

        assertTrue(result.isPresent());
        assertEquals("escola-alfa", result.get().slug());
    }

    @Test
    void findBySlugRetornaOrganizacao() {
        Organization o = organization();
        when(jpa.findBySlug("escola-alfa")).thenReturn(Optional.of(entity(o)));

        assertTrue(adapter.findBySlug("escola-alfa").isPresent());
    }

    @Test
    void findAllRetornaLista() {
        when(jpa.findAll(any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(
                        List.of(entity(organization()))));

        assertEquals(1, adapter.findAll(0, 20).size());
    }

    @Test
    void saveCriaEntidade() {
        Organization o = organization();
        when(jpa.findById(o.id())).thenReturn(Optional.empty());
        when(jpa.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Organization saved = adapter.save(o);

        assertEquals("Escola Alfa", saved.name());
        verify(jpa).save(any(OrganizationEntity.class));
    }
}

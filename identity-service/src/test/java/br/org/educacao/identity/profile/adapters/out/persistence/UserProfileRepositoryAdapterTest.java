package br.org.educacao.identity.profile.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.profile.adapters.out.persistence.entity.UserProfileEntity;
import br.org.educacao.identity.profile.adapters.out.persistence.repository.UserProfileJpaRepository;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class UserProfileRepositoryAdapterTest {

    @Mock
    UserProfileJpaRepository jpa;

    @InjectMocks
    UserProfileRepositoryAdapter adapter;

    private UserProfile profile() {
        return new UserProfile(UUID.randomUUID(), "https://idp.test", "sub-1", "Ana",
                ProfileStatus.ACTIVE, 2);
    }

    private UserProfileEntity entity(UserProfile p) {
        return new UserProfileEntity(p.id(), p.issuer(), p.subject(), p.displayName(),
                p.status(), p.accessRevision());
    }

    @Test
    void findByIssuerAndSubjectRetornaPerfil() {
        UserProfile p = profile();
        when(jpa.findByIssuerAndSubject(p.issuer(), p.subject()))
                .thenReturn(Optional.of(entity(p)));

        var result = adapter.findByIssuerAndSubject(p.issuer(), p.subject());

        assertTrue(result.isPresent());
        assertEquals("Ana", result.get().displayName());
    }

    @Test
    void findByIdRetornaPerfil() {
        UserProfile p = profile();
        when(jpa.findById(p.id())).thenReturn(Optional.of(entity(p)));

        assertTrue(adapter.findById(p.id()).isPresent());
    }

    @Test
    void saveNovoCriaEntidade() {
        UserProfile p = profile();
        when(jpa.findById(p.id())).thenReturn(Optional.empty());
        when(jpa.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UserProfile saved = adapter.save(p);

        assertEquals(2, saved.accessRevision());
    }

    @Test
    void saveExistenteAtualizaCampos() {
        UserProfile p = profile();
        UserProfile renamed = p.rename("Ana Silva");
        when(jpa.findById(p.id())).thenReturn(Optional.of(entity(p)));
        when(jpa.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertEquals("Ana Silva", adapter.save(renamed).displayName());
    }

    @Test
    void incrementAccessRevisionDelegaAoJpa() {
        UUID id = UUID.randomUUID();

        adapter.incrementAccessRevision(id);

        verify(jpa).incrementAccessRevision(id);
    }

    @Test
    void findPageSemStatusUsaFindAll() {
        UserProfile p = profile();
        when(jpa.findAll(any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entity(p)), PageRequest.of(0, 20), 1));

        var page = adapter.findPage(null, 0, 20, "createdAt,desc");

        assertEquals(1, page.items().size());
        assertEquals(1, page.total());
    }

    @Test
    void findPageComStatusEOrdenacaoAsc() {
        UserProfile p = profile();
        when(jpa.findByStatus(any(), any()))
                .thenReturn(new PageImpl<>(List.of(entity(p)), PageRequest.of(0, 20), 1));

        var page = adapter.findPage("ACTIVE", 0, 20, "displayName,asc");

        assertEquals(1, page.items().size());
        verify(jpa).findByStatus(any(), any());
    }

    @Test
    void findPageComSortInvalidoUsaCreatedAtDesc() {
        when(jpa.findAll(any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        var page = adapter.findPage("", -1, 0, "injection;DROP,asc");

        assertEquals(0, page.page());
        assertEquals(1, page.size());
    }
}

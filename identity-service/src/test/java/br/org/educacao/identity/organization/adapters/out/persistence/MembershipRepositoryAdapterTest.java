package br.org.educacao.identity.organization.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import br.org.educacao.identity.organization.adapters.out.persistence.entity.MembershipEntity;
import br.org.educacao.identity.organization.adapters.out.persistence.repository.MembershipJpaRepository;
import br.org.educacao.identity.organization.domain.model.Membership;
import br.org.educacao.identity.organization.domain.model.MembershipStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MembershipRepositoryAdapterTest {

    @Mock
    MembershipJpaRepository jpa;

    @InjectMocks
    MembershipRepositoryAdapter adapter;

    private Membership membership() {
        return new Membership(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "MEMBER", MembershipStatus.ACTIVE);
    }

    private MembershipEntity entity(Membership m) {
        return new MembershipEntity(m.id(), m.organizationId(), m.userId(), m.role(), m.status());
    }

    @Test
    void findActiveRetornaMembership() {
        Membership m = membership();
        when(jpa.findByOrganizationIdAndUserIdAndStatus(m.organizationId(), m.userId(),
                MembershipStatus.ACTIVE)).thenReturn(Optional.of(entity(m)));

        var result = adapter.findActive(m.organizationId(), m.userId());

        assertTrue(result.isPresent());
        assertEquals("MEMBER", result.get().role());
    }

    @Test
    void findByUserIdRetornaLista() {
        Membership m = membership();
        when(jpa.findByUserId(m.userId())).thenReturn(List.of(entity(m)));

        assertEquals(1, adapter.findByUserId(m.userId()).size());
    }

    @Test
    void saveNovoCriaEntidade() {
        Membership m = membership();
        when(jpa.findById(m.id())).thenReturn(Optional.empty());
        when(jpa.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertEquals("MEMBER", adapter.save(m).role());
    }

    @Test
    void saveExistenteAtualizaPapelEStatus() {
        Membership m = membership();
        Membership removed = m.remove();
        when(jpa.findById(m.id())).thenReturn(Optional.of(entity(m)));
        when(jpa.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Membership saved = adapter.save(removed);

        assertEquals(MembershipStatus.REMOVED, saved.status());
    }
}

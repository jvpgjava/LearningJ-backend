package br.org.educacao.identity.organization.application.port.out;

import br.org.educacao.identity.organization.domain.model.Membership;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipRepository {

    Optional<Membership> findActive(UUID organizationId, UUID userId);

    List<Membership> findByUserId(UUID userId);

    Membership save(Membership membership);
}

package br.org.educacao.identity.invitation.application.port.out;

import br.org.educacao.identity.invitation.domain.model.Invitation;
import java.util.Optional;
import java.util.UUID;

public interface InvitationRepository {

    Optional<Invitation> findByTokenHash(String tokenHash);

    Invitation save(Invitation invitation);
}

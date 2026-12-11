package br.org.educacao.identity.invitation.adapters.out.persistence.repository;

import br.org.educacao.identity.invitation.adapters.out.persistence.entity.InvitationEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvitationJpaRepository extends JpaRepository<InvitationEntity, UUID> {

    Optional<InvitationEntity> findByTokenHash(String tokenHash);
}

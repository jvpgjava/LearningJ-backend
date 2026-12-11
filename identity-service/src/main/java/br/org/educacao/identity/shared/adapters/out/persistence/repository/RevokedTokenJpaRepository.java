package br.org.educacao.identity.shared.adapters.out.persistence.repository;

import br.org.educacao.identity.shared.adapters.out.persistence.entity.RevokedTokenEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevokedTokenJpaRepository extends JpaRepository<RevokedTokenEntity, String> {
}

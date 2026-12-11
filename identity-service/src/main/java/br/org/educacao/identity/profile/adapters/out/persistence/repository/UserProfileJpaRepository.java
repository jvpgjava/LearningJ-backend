package br.org.educacao.identity.profile.adapters.out.persistence.repository;

import br.org.educacao.identity.profile.adapters.out.persistence.entity.UserProfileEntity;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserProfileJpaRepository extends JpaRepository<UserProfileEntity, UUID> {

    Optional<UserProfileEntity> findByIssuerAndSubject(String issuer, String subject);

    Page<UserProfileEntity> findByStatus(ProfileStatus status, Pageable pageable);

    @Modifying
    @Query("UPDATE UserProfileEntity p SET p.accessRevision = p.accessRevision + 1 WHERE p.id = :id")
    void incrementAccessRevision(@Param("id") UUID id);
}

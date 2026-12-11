package br.org.educacao.identity.organization.application.port.out;

import br.org.educacao.identity.organization.domain.model.Organization;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizationRepository {

    Optional<Organization> findById(UUID id);

    Optional<Organization> findBySlug(String slug);

    List<Organization> findAll(int page, int size);

    Organization save(Organization organization);
}

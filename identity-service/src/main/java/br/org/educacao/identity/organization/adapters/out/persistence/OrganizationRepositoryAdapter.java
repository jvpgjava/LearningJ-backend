package br.org.educacao.identity.organization.adapters.out.persistence;

import br.org.educacao.identity.organization.adapters.out.persistence.entity.OrganizationEntity;
import br.org.educacao.identity.organization.adapters.out.persistence.repository.OrganizationJpaRepository;
import br.org.educacao.identity.organization.application.port.out.OrganizationRepository;
import br.org.educacao.identity.organization.domain.model.Organization;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
public class OrganizationRepositoryAdapter implements OrganizationRepository {

    private final OrganizationJpaRepository jpa;

    public OrganizationRepositoryAdapter(OrganizationJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Organization> findById(UUID id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<Organization> findBySlug(String slug) {
        return jpa.findBySlug(slug).map(this::toDomain);
    }

    @Override
    public List<Organization> findAll(int page, int size) {
        return jpa.findAll(PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public Organization save(Organization organization) {
        OrganizationEntity entity = jpa.findById(organization.id())
                .orElseGet(() -> new OrganizationEntity(organization.id(), organization.name(),
                        organization.slug(), organization.status()));
        return toDomain(jpa.save(entity));
    }

    private Organization toDomain(OrganizationEntity entity) {
        return new Organization(entity.getId(), entity.getName(), entity.getSlug(), entity.getStatus());
    }
}

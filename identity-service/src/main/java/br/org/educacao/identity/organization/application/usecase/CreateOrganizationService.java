package br.org.educacao.identity.organization.application.usecase;

import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.organization.application.port.out.MembershipRepository;
import br.org.educacao.identity.organization.application.port.out.OrganizationRepository;
import br.org.educacao.identity.organization.domain.model.Membership;
import br.org.educacao.identity.organization.domain.model.MembershipStatus;
import br.org.educacao.identity.organization.domain.model.Organization;
import br.org.educacao.identity.organization.domain.model.OrganizationStatus;
import br.org.educacao.identity.shared.domain.exception.ConflictException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CreateOrganizationService {

    private final OrganizationRepository organizations;
    private final MembershipRepository memberships;
    private final AuthorizationService authorization;

    public CreateOrganizationService(OrganizationRepository organizations,
                                     MembershipRepository memberships,
                                     AuthorizationService authorization) {
        this.organizations = organizations;
        this.memberships = memberships;
        this.authorization = authorization;
    }

    @Transactional
    public Organization create(UUID creatorId, String name, String slug) {
        authorization.require(creatorId, "organization:create", "GLOBAL", null);
        if (organizations.findBySlug(slug).isPresent()) {
            throw new ConflictException("slug já em uso");
        }
        Organization organization = organizations.save(new Organization(
                UUID.randomUUID(), name, slug, OrganizationStatus.ACTIVE));
        memberships.save(new Membership(UUID.randomUUID(), organization.id(), creatorId,
                "ORGANIZATION_ADMIN", MembershipStatus.ACTIVE));
        return organization;
    }
}

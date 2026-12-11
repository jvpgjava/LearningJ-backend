package br.org.educacao.identity.organization.adapters.in.web.v1.dto.response;

import br.org.educacao.identity.organization.domain.model.Organization;
import java.util.UUID;

public record OrganizationResponse(UUID id, String name, String slug, String status) {

    public static OrganizationResponse from(Organization organization) {
        return new OrganizationResponse(organization.id(), organization.name(),
                organization.slug(), organization.status().name());
    }
}

package br.org.educacao.identity.organization.adapters.in.web.v1.controller;

import br.org.educacao.identity.invitation.application.usecase.AcceptInvitationService;
import br.org.educacao.identity.invitation.application.usecase.CreateInvitationService;
import br.org.educacao.identity.organization.adapters.in.web.v1.dto.request.AcceptInvitationRequest;
import br.org.educacao.identity.organization.adapters.in.web.v1.dto.request.CreateInvitationRequest;
import br.org.educacao.identity.organization.adapters.in.web.v1.dto.request.CreateOrganizationRequest;
import br.org.educacao.identity.organization.adapters.in.web.v1.dto.response.InvitationResponse;
import br.org.educacao.identity.organization.adapters.in.web.v1.dto.response.OrganizationResponse;
import br.org.educacao.identity.organization.application.port.out.OrganizationRepository;
import br.org.educacao.identity.organization.application.usecase.CreateOrganizationService;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.adapters.in.web.CurrentActor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class OrganizationController {

    private final CreateOrganizationService createOrganization;
    private final OrganizationRepository organizations;
    private final CreateInvitationService createInvitation;
    private final AcceptInvitationService acceptInvitation;

    public OrganizationController(CreateOrganizationService createOrganization,
                                  OrganizationRepository organizations,
                                  CreateInvitationService createInvitation,
                                  AcceptInvitationService acceptInvitation) {
        this.createOrganization = createOrganization;
        this.organizations = organizations;
        this.createInvitation = createInvitation;
        this.acceptInvitation = acceptInvitation;
    }

    @GetMapping("/organizations")
    public List<OrganizationResponse> list(@RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return organizations.findAll(page, size).stream()
                .map(OrganizationResponse::from).toList();
    }

    @PostMapping("/organizations")
    public ResponseEntity<OrganizationResponse> create(HttpServletRequest request,
                                                       @Valid @RequestBody CreateOrganizationRequest body) {
        UserProfile actor = CurrentActor.requireProfile(request);
        var organization = createOrganization.create(actor.id(), body.name(), body.slug());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(OrganizationResponse.from(organization));
    }

    @PostMapping("/organizations/{id}/invitations")
    public ResponseEntity<InvitationResponse> invite(HttpServletRequest request,
                                                     @PathVariable UUID id,
                                                     @Valid @RequestBody CreateInvitationRequest body) {
        UserProfile actor = CurrentActor.requireProfile(request);
        var created = createInvitation.create(actor.id(), id, body.invitedRole());
        var invitation = created.invitation();
        return ResponseEntity.status(HttpStatus.CREATED).body(new InvitationResponse(
                invitation.id(), invitation.organizationId(), invitation.invitedRole(),
                invitation.expiresAt(), created.token()));
    }

    @PostMapping("/invitations/accept")
    public ResponseEntity<Void> accept(HttpServletRequest request,
                                       @Valid @RequestBody AcceptInvitationRequest body) {
        UserProfile actor = CurrentActor.requireProfile(request);
        acceptInvitation.accept(actor.id(), body.token());
        return ResponseEntity.noContent().build();
    }
}

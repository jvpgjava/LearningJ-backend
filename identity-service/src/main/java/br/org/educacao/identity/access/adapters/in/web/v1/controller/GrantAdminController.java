package br.org.educacao.identity.access.adapters.in.web.v1.controller;

import br.org.educacao.identity.access.adapters.in.web.v1.dto.request.GrantRequest;
import br.org.educacao.identity.access.adapters.in.web.v1.dto.response.GrantResponse;
import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.access.application.port.in.GrantRoleUseCase;
import br.org.educacao.identity.access.application.port.in.RevokeGrantUseCase;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.adapters.in.web.CurrentActor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/grants")
public class GrantAdminController {

    private final GrantRoleUseCase grantRole;
    private final RevokeGrantUseCase revokeGrant;
    private final AuthorizationService authorization;

    public GrantAdminController(GrantRoleUseCase grantRole, RevokeGrantUseCase revokeGrant,
                                AuthorizationService authorization) {
        this.grantRole = grantRole;
        this.revokeGrant = revokeGrant;
        this.authorization = authorization;
    }

    @PostMapping
    public ResponseEntity<GrantResponse> assign(HttpServletRequest request,
                                                @Valid @RequestBody GrantRequest body) {
        UserProfile grantor = CurrentActor.requireProfile(request);
        // Defesa em profundidade, mesmo padrão do RoleAdminController: o
        // serviço já verifica a delegação (role:assign, sem
        // autoatribuição, rank), mas o endpoint nega antes quem não tem
        // role:assign global. Concessões escopadas via HTTP passam a
        // exigir role:assign global; os fluxos internos (decisão de
        // pedido de criador, aceite de convite) usam SystemGrantUseCase
        // e não passam por este endpoint.
        authorization.require(grantor.id(), "role:assign", "GLOBAL", null);
        var grant = grantRole.assign(grantor.id(), body.userId(), body.roleCode(),
                body.scopeType(), body.scopeId(), body.startsAt(), body.expiresAt());
        return ResponseEntity.status(HttpStatus.CREATED).body(GrantResponse.from(grant));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> revoke(HttpServletRequest request, @PathVariable UUID id) {
        UserProfile grantor = CurrentActor.requireProfile(request);
        revokeGrant.revoke(grantor.id(), id);
        return ResponseEntity.noContent().build();
    }
}

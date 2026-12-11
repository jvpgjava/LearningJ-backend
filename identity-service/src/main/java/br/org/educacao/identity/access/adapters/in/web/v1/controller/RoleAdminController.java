package br.org.educacao.identity.access.adapters.in.web.v1.controller;

import br.org.educacao.identity.access.adapters.in.web.v1.dto.request.RoleRequest;
import br.org.educacao.identity.access.adapters.in.web.v1.dto.request.RoleUpdateRequest;
import br.org.educacao.identity.access.adapters.in.web.v1.dto.response.RoleResponse;
import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.access.application.port.in.RoleAdminUseCase;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.adapters.in.web.CurrentActor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class RoleAdminController {

    private final RoleAdminUseCase roleAdmin;
    private final AuthorizationService authorization;

    public RoleAdminController(RoleAdminUseCase roleAdmin, AuthorizationService authorization) {
        this.roleAdmin = roleAdmin;
        this.authorization = authorization;
    }

    @GetMapping("/roles")
    public List<RoleResponse> listRoles(HttpServletRequest request) {
        UserProfile actor = CurrentActor.requireProfile(request);
        authorization.require(actor.id(), "role:assign", "GLOBAL", null);
        return roleAdmin.list().stream().map(RoleResponse::from).toList();
    }

    @PostMapping("/roles")
    public ResponseEntity<RoleResponse> createRole(HttpServletRequest request,
                                                   @Valid @RequestBody RoleRequest body) {
        UserProfile actor = CurrentActor.requireProfile(request);
        authorization.require(actor.id(), "role:assign", "GLOBAL", null);
        var role = roleAdmin.create(body.code(), body.description(), body.rank(), body.permissions());
        return ResponseEntity.status(HttpStatus.CREATED).body(RoleResponse.from(role));
    }

    @PatchMapping("/roles/{code}")
    public RoleResponse updateRole(HttpServletRequest request, @PathVariable String code,
                                   @Valid @RequestBody RoleUpdateRequest body) {
        UserProfile actor = CurrentActor.requireProfile(request);
        authorization.require(actor.id(), "role:assign", "GLOBAL", null);
        return RoleResponse.from(roleAdmin.update(code, body.description(), body.rank(),
                body.permissions()));
    }
}

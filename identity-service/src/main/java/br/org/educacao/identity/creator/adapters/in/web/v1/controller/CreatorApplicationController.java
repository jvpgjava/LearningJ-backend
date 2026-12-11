package br.org.educacao.identity.creator.adapters.in.web.v1.controller;

import br.org.educacao.identity.access.application.port.in.AuthorizationService;
import br.org.educacao.identity.creator.adapters.in.web.v1.dto.request.CreatorApplicationRequest;
import br.org.educacao.identity.creator.adapters.in.web.v1.dto.request.CreatorDecisionRequest;
import br.org.educacao.identity.creator.adapters.in.web.v1.dto.response.CreatorApplicationResponse;
import br.org.educacao.identity.creator.application.port.in.DecideCreatorApplicationUseCase;
import br.org.educacao.identity.creator.application.port.in.SubmitCreatorApplicationUseCase;
import br.org.educacao.identity.creator.application.port.out.CreatorApplicationRepository;
import br.org.educacao.identity.creator.domain.model.ApplicationStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.adapters.in.web.CurrentActor;
import br.org.educacao.identity.shared.domain.exception.ForbiddenException;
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
@RequestMapping("/api/v1/creator-applications")
public class CreatorApplicationController {

    private final SubmitCreatorApplicationUseCase submit;
    private final DecideCreatorApplicationUseCase decide;
    private final CreatorApplicationRepository applications;
    private final AuthorizationService authorization;

    public CreatorApplicationController(SubmitCreatorApplicationUseCase submit,
                                        DecideCreatorApplicationUseCase decide,
                                        CreatorApplicationRepository applications,
                                        AuthorizationService authorization) {
        this.submit = submit;
        this.decide = decide;
        this.applications = applications;
        this.authorization = authorization;
    }

    @PostMapping
    public ResponseEntity<CreatorApplicationResponse> submit(HttpServletRequest request,
                                                             @Valid @RequestBody CreatorApplicationRequest body) {
        UserProfile actor = CurrentActor.requireProfile(request);
        var application = submit.submit(actor.id(), body.requestedRole(), body.justification(),
                body.scopeType(), body.scopeId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(CreatorApplicationResponse.from(application));
    }

    @GetMapping
    public List<CreatorApplicationResponse> list(HttpServletRequest request,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size,
                                                 @RequestParam(required = false) String queue) {
        UserProfile actor = CurrentActor.requireProfile(request);
        if ("review".equals(queue)) {
            if (!authorization.isAllowed(actor.id(), "creator:review", "GLOBAL", null)) {
                throw new ForbiddenException("fila de revisão restrita a revisores");
            }
            return applications.findPending(page, size).stream()
                    .map(CreatorApplicationResponse::from).toList();
        }
        return applications.findByUserId(actor.id()).stream()
                .map(CreatorApplicationResponse::from).toList();
    }

    @PostMapping("/{id}/decision")
    public CreatorApplicationResponse decide(HttpServletRequest request, @PathVariable UUID id,
                                             @Valid @RequestBody CreatorDecisionRequest body) {
        if (body.decision() == ApplicationStatus.PENDING || body.decision() == ApplicationStatus.REVOKED) {
            throw new IllegalArgumentException("decisão deve ser APPROVED ou REJECTED");
        }
        UserProfile actor = CurrentActor.requireProfile(request);
        return CreatorApplicationResponse.from(decide.decide(actor.id(), id, body.decision()));
    }
}

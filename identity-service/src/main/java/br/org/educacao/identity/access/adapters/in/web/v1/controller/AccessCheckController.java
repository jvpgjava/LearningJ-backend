package br.org.educacao.identity.access.adapters.in.web.v1.controller;

import br.org.educacao.identity.access.adapters.in.web.v1.dto.request.AccessCheckRequest;
import br.org.educacao.identity.access.adapters.in.web.v1.dto.response.AccessCheckResponse;
import br.org.educacao.identity.access.application.port.in.AccessCheckUseCase;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1/access")
public class AccessCheckController {

    private final AccessCheckUseCase accessCheck;

    public AccessCheckController(AccessCheckUseCase accessCheck) {
        this.accessCheck = accessCheck;
    }

    @PostMapping("/check")
    public AccessCheckResponse check(@Valid @RequestBody AccessCheckRequest request) {
        return AccessCheckResponse.from(accessCheck.check(
                request.userId(), request.action(), request.scopeType(), request.scopeId()));
    }
}

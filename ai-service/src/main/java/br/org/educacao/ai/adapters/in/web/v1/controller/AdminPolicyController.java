package br.org.educacao.ai.adapters.in.web.v1.controller;

import br.org.educacao.ai.adapters.in.web.v1.ActorResolver;
import br.org.educacao.ai.adapters.in.web.v1.dto.request.AiRequests;
import br.org.educacao.ai.adapters.in.web.v1.dto.response.AiResponses;
import br.org.educacao.ai.quota.application.usecase.QuotaService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Políticas de quota (permissão ai:manage no identity-service). */
@RestController
@RequestMapping("/api/v1/admin/ai/policies")
public class AdminPolicyController {

    private final QuotaService quotas;

    public AdminPolicyController(QuotaService quotas) {
        this.quotas = quotas;
    }

    @GetMapping
    public AiResponses.PolicyResponse get(Authentication authentication) {
        return AiResponses.PolicyResponse.from(
                quotas.requirePolicyAdmin(ActorResolver.currentUserId(authentication)));
    }

    @PatchMapping
    public AiResponses.PolicyResponse update(
            Authentication authentication,
            @Valid @RequestBody AiRequests.UpdatePolicyRequest request) {
        return AiResponses.PolicyResponse.from(quotas.updatePolicy(
                ActorResolver.currentUserId(authentication), request.dailyTokenBudget(),
                request.dailyRequestBudget(), request.maxConcurrentPerUser(),
                request.maxOutputTokens()));
    }
}

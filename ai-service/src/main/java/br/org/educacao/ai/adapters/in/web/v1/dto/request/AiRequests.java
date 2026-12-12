package br.org.educacao.ai.adapters.in.web.v1.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class AiRequests {

    private AiRequests() {
    }

    public record CreateConversationRequest(@NotNull UUID courseId, UUID lessonId,
                                            @Size(max = 200) String title) {
    }

    public record SendMessageRequest(@NotBlank @Size(max = 4000) String content,
                                     @Size(max = 16) String action,
                                     @Size(max = 128) String idempotencyKey) {
    }

    public record UpdatePolicyRequest(@Min(1) long dailyTokenBudget,
                                      @Min(1) long dailyRequestBudget,
                                      @Min(1) @Max(20) int maxConcurrentPerUser,
                                      @Min(64) @Max(8192) int maxOutputTokens) {
    }
}

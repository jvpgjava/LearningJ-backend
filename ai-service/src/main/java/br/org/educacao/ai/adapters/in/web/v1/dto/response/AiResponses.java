package br.org.educacao.ai.adapters.in.web.v1.dto.response;

import br.org.educacao.ai.quota.domain.model.QuotaPolicy;
import br.org.educacao.ai.tutor.application.port.in.TutorUseCase;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AiResponses {

    private AiResponses() {
    }

    public record ConversationResponse(UUID id, UUID courseId, UUID lessonId, String title,
                                       String status, Instant createdAt, Instant updatedAt) {

        public static ConversationResponse from(TutorUseCase.ConversationView view) {
            return new ConversationResponse(view.id(), view.courseId(), view.lessonId(),
                    view.title(), view.status(), view.createdAt(), view.updatedAt());
        }
    }

    public record CitationResponse(UUID citationId, UUID materialId, int revision,
                                   String locator, boolean revoked) {

        public static CitationResponse from(TutorUseCase.CitationView view) {
            return new CitationResponse(view.citationId(), view.materialId(), view.revision(),
                    view.locator(), view.revoked());
        }
    }

    public record MessageResponse(UUID id, String role, String content, String status,
                                  String provider, String model,
                                  List<CitationResponse> citations, Instant createdAt) {

        public static MessageResponse from(TutorUseCase.MessageView view) {
            return new MessageResponse(view.id(), view.role(), view.content(), view.status(),
                    view.provider(), view.model(),
                    view.citations().stream().map(CitationResponse::from).toList(),
                    view.createdAt());
        }
    }

    public record HistoryResponse(List<MessageResponse> messages, String nextCursor) {

        public static HistoryResponse from(TutorUseCase.HistoryPage page) {
            return new HistoryResponse(
                    page.messages().stream().map(MessageResponse::from).toList(),
                    page.nextCursor());
        }
    }

    public record UsageResponse(Instant periodStart, Instant periodEnd, long requestsUsed,
                                long requestBudget, long tokensUsed, long tokenBudget,
                                long estimatedCostMicros, String provider, String model,
                                boolean fallback) {

        public static UsageResponse from(TutorUseCase.UsageView view) {
            return new UsageResponse(view.periodStart(), view.periodEnd(), view.requestsUsed(),
                    view.requestBudget(), view.tokensUsed(), view.tokenBudget(),
                    view.estimatedCostMicros(), view.provider(), view.model(), view.fallback());
        }
    }

    public record PolicyResponse(long dailyTokenBudget, long dailyRequestBudget,
                                 int maxConcurrentPerUser, int maxOutputTokens,
                                 Instant updatedAt, UUID updatedBy) {

        public static PolicyResponse from(QuotaPolicy policy) {
            return new PolicyResponse(policy.dailyTokenBudget(), policy.dailyRequestBudget(),
                    policy.maxConcurrentPerUser(), policy.maxOutputTokens(),
                    policy.updatedAt(), policy.updatedBy());
        }
    }
}

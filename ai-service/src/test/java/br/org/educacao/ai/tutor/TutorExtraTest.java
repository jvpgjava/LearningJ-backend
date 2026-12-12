package br.org.educacao.ai.tutor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.org.educacao.ai.conversation.domain.model.Citation;
import br.org.educacao.ai.conversation.domain.model.Message;
import br.org.educacao.ai.provider.adapters.out.ExtractiveFallbackProvider;
import br.org.educacao.ai.provider.application.port.out.ProviderPort;
import br.org.educacao.ai.quota.application.usecase.QuotaService;
import br.org.educacao.ai.quota.domain.model.QuotaPolicy;
import br.org.educacao.ai.shared.application.port.out.CourseAccessPort;
import br.org.educacao.ai.tutor.application.port.out.KnowledgeRetrievalPort;
import br.org.educacao.ai.tutor.application.usecase.TutorService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TutorExtraTest {

    private static final UUID STUDENT = UUID.randomUUID();
    private static final UUID COURSE = UUID.randomUUID();

    private TutorService tutor(FakeAiStore store, ProviderPort provider) {
        CourseAccessPort access = (u, c, l) -> new CourseAccessPort.CourseAccess(
                true, false, true, "PUBLISHED", true);
        KnowledgeRetrievalPort retrieval = (a, c, l, q, k) -> List.of();
        QuotaService quotas = new QuotaService(store, (u, a, s, id) -> false,
                50000, 100, 2, 1024);
        return new TutorService(store, access, retrieval, provider, quotas, 0);
    }

    private ProviderPort provider(java.util.function.Function<ProviderPort.TokenSink,
            ProviderPort.ProviderResult> behavior) {
        return new ProviderPort() {
            @Override
            public String providerName() {
                return "http";
            }

            @Override
            public String modelName() {
                return "modelo-x";
            }

            @Override
            public boolean isFallback() {
                return false;
            }

            @Override
            public ProviderResult stream(ProviderRequest request, TokenSink sink) {
                return behavior.apply(sink);
            }
        };
    }

    @Test
    void historicoPaginadoPorCursor() {
        FakeAiStore store = new FakeAiStore();
        TutorService tutor = tutor(store, new ExtractiveFallbackProvider());
        UUID conversationId = tutor.createConversation(STUDENT, COURSE, null, "  ").id();
        assertNull(tutor.getConversation(STUDENT, conversationId).title());
        for (int i = 0; i < 3; i++) {
            tutor.sendMessage(STUDENT, conversationId, "pergunta " + i, "ASK", null,
                    new TutorServiceTest.CollectingSink());
        }
        var page1 = tutor.history(STUDENT, conversationId, 4, null);
        assertEquals(4, page1.messages().size());
        assertTrue(page1.nextCursor() != null);
        var page2 = tutor.history(STUDENT, conversationId, 4, page1.nextCursor());
        assertEquals(2, page2.messages().size());
        assertNull(page2.nextCursor());
        assertThrows(Exception.class,
                () -> tutor.history(STUDENT, conversationId, 4, "cursor-invalido!!"));
        assertEquals(1, tutor.listConversations(STUDENT, 0).size());
    }

    @Test
    void falhaDoProvedorViraEventoErrorEMensagemFailed() {
        FakeAiStore store = new FakeAiStore();
        TutorService tutor = tutor(store, provider(sink -> {
            sink.onToken("parcial");
            throw new ProviderPort.ProviderException("PROVIDER_UNAVAILABLE", "indisponível");
        }));
        UUID conversationId = tutor.createConversation(STUDENT, COURSE, null, null).id();
        var sink = new TutorServiceTest.CollectingSink();
        tutor.sendMessage(STUDENT, conversationId, "oi?", "ASK", null, sink);
        assertEquals("PROVIDER_UNAVAILABLE", sink.errorCode);
        var history = tutor.history(STUDENT, conversationId, 20, null);
        assertEquals("FAILED", history.messages().get(1).status());
    }

    @Test
    void respostaVaziaDoProvedorTemFallbackTextual() {
        FakeAiStore store = new FakeAiStore();
        TutorService tutor = tutor(store, provider(sink ->
                new ProviderPort.ProviderResult("http", "modelo-x", 1, 1, false)));
        UUID conversationId = tutor.createConversation(STUDENT, COURSE, null, null).id();
        var sink = new TutorServiceTest.CollectingSink();
        tutor.sendMessage(STUDENT, conversationId, "oi?", "ASK", null, sink);
        assertEquals("COMPLETED", sink.done.status());
        var history = tutor.history(STUDENT, conversationId, 20, null);
        assertTrue(history.messages().get(1).content().contains("Não consegui"));
    }

    @Test
    void validacoesDeEntradaEUsage() {
        FakeAiStore store = new FakeAiStore();
        TutorService tutor = tutor(store, new ExtractiveFallbackProvider());
        UUID conversationId = tutor.createConversation(STUDENT, COURSE, null, null).id();
        assertThrows(IllegalArgumentException.class, () -> tutor.sendMessage(
                STUDENT, conversationId, " ", "ASK", null,
                new TutorServiceTest.CollectingSink()));
        assertThrows(IllegalArgumentException.class, () -> tutor.sendMessage(
                STUDENT, conversationId, "oi", "INVALIDA", null,
                new TutorServiceTest.CollectingSink()));
        assertThrows(IllegalArgumentException.class,
                () -> tutor.preflightSend(STUDENT, conversationId, "x".repeat(4001), "ASK"));
        tutor.preflightSend(STUDENT, conversationId, "oi?", null);
        var usage = tutor.usage(STUDENT);
        assertEquals(0, usage.requestsUsed());
        assertTrue(usage.fallback());
    }

    @Test
    void validacaoDeDominioEPolitica() {
        Instant now = Instant.now();
        assertThrows(IllegalArgumentException.class, () -> new Message(
                UUID.randomUUID(), UUID.randomUUID(), "SYSTEM", "x", "COMPLETED",
                null, null, 0, 0, null, null, now));
        assertThrows(IllegalArgumentException.class, () -> new Message(
                UUID.randomUUID(), UUID.randomUUID(), "USER", " ", "COMPLETED",
                null, null, 0, 0, null, null, now));
        assertThrows(IllegalArgumentException.class, () -> new Citation(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 0, "loc", false));
        assertThrows(IllegalArgumentException.class,
                () -> new QuotaPolicy(1, 1, 21, 1024, now, null));
        assertThrows(IllegalArgumentException.class,
                () -> new QuotaPolicy(1, 1, 2, 32, now, null));
    }
}

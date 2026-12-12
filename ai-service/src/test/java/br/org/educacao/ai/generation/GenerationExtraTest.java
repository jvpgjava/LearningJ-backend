package br.org.educacao.ai.generation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import br.org.educacao.ai.generation.adapters.out.http.EducationImportClient;
import br.org.educacao.ai.generation.application.usecase.CodeArenaService;
import br.org.educacao.ai.generation.application.usecase.GenerationService;
import br.org.educacao.ai.generation.application.usecase.OfflineStructuredGenerator;
import br.org.educacao.ai.generation.application.usecase.StructuredOutputValidator;
import br.org.educacao.ai.generation.domain.model.GenerationJob;
import br.org.educacao.ai.generation.domain.model.GenerationKind;
import br.org.educacao.ai.generation.domain.model.JobStatus;
import br.org.educacao.ai.provider.application.port.out.ProviderPort;
import br.org.educacao.ai.quota.application.usecase.QuotaService;
import br.org.educacao.ai.quota.domain.model.QuotaPolicy;
import br.org.educacao.ai.shared.application.port.out.AuthorizationPort;
import br.org.educacao.ai.shared.domain.exception.UnavailableException;
import br.org.educacao.ai.tutor.FakeAiStore;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GenerationExtraTest {

    private QuotaService quotas() {
        QuotaService quotas = mock(QuotaService.class);
        QuotaService.Reservation reservation = mock(QuotaService.Reservation.class);
        when(reservation.policy()).thenReturn(
                new QuotaPolicy(50000, 100, 2, 1024, Instant.EPOCH, null));
        when(quotas.reserve(any(), anyLong())).thenReturn(reservation);
        return quotas;
    }

    private ProviderPort providerReturning(String output) {
        return new ProviderPort() {
            public String providerName() {
                return "fake";
            }

            public String modelName() {
                return "fake-1";
            }

            public boolean isFallback() {
                return false;
            }

            public ProviderResult stream(ProviderRequest request, TokenSink sink) {
                sink.onToken(output);
                return new ProviderResult("fake", "fake-1", 10, 20, false);
            }
        };
    }

    @Test
    void provedorRealValidoCompletaSemFallback() {
        UUID actor = UUID.randomUUID();
        GenerationServiceTest.FakeGenerationStore store =
                new GenerationServiceTest.FakeGenerationStore();
        AuthorizationPort authorization = (u, a, s, id) -> true;
        String output = new OfflineStructuredGenerator()
                .generate(GenerationKind.FLASHCARDS, "frações", null, null);
        GenerationService service = new GenerationService(store, authorization, quotas(),
                new FakeAiStore(), providerReturning("```json\n" + output + "\n```"),
                new OfflineStructuredGenerator(), new StructuredOutputValidator(),
                (a, j, k, c, key) -> UUID.randomUUID(), (id, type, event, payload) -> {
                }, Runnable::run);
        GenerationJob created = service.create(actor, new GenerationService.CreateCommand(
                GenerationKind.FLASHCARDS, "frações", null, null, null));
        GenerationJob done = service.get(actor, created.id());
        assertEquals(JobStatus.PENDING_REVIEW, done.status());
        assertEquals(false, done.fallback());
        assertEquals(JobStatus.REJECTED, service.review(actor, created.id(), false).status());
    }

    @Test
    void cancelarJobNaFilaEValidacoesDeEntrada() {
        UUID actor = UUID.randomUUID();
        GenerationServiceTest.FakeGenerationStore store =
                new GenerationServiceTest.FakeGenerationStore();
        AuthorizationPort authorization = (u, a, s, id) -> true;
        List<Runnable> queued = new ArrayList<>();
        GenerationService service = new GenerationService(store, authorization, quotas(),
                new FakeAiStore(), providerReturning("{}"), new OfflineStructuredGenerator(),
                new StructuredOutputValidator(), (a, j, k, c, key) -> UUID.randomUUID(),
                (id, type, event, payload) -> {
                }, queued::add);
        GenerationJob created = service.create(actor, new GenerationService.CreateCommand(
                GenerationKind.CHALLENGE, "  arrays\n\u0001 ", null, "java", null));
        assertEquals("EASY", created.difficulty());
        assertEquals("JAVA", created.language());
        assertEquals(JobStatus.CANCELLED, service.cancel(actor, created.id()).status());
        queued.forEach(Runnable::run);
        assertEquals(JobStatus.CANCELLED, service.get(actor, created.id()).status());
        assertThrows(IllegalArgumentException.class, () -> service.create(actor,
                new GenerationService.CreateCommand(GenerationKind.SUMMARY, " ", null, null,
                        null)));
        assertThrows(IllegalArgumentException.class, () -> service.create(actor,
                new GenerationService.CreateCommand(GenerationKind.SUMMARY, "x", "EXTREME",
                        null, null)));
        assertThrows(IllegalArgumentException.class, () -> service.create(actor,
                new GenerationService.CreateCommand(GenerationKind.SUMMARY, "x", null,
                        "linguagem!", null)));
    }

    @Test
    void arenaComProvedorRealEInvalido() {
        UUID actor = UUID.randomUUID();
        AuthorizationPort authorization = (u, a, s, id) -> true;
        CodeArenaService arena = new CodeArenaService(authorization, quotas(), new FakeAiStore(),
                providerReturning("{\"hint\":\"pense no resto\",\"level\":1}"),
                new OfflineStructuredGenerator(), new StructuredOutputValidator());
        assertTrue(arena.hint(actor, "some pares", 1, null).contentJson().contains("resto"));
        CodeArenaService broken = new CodeArenaService(authorization, quotas(), new FakeAiStore(),
                providerReturning("sem json"), new OfflineStructuredGenerator(),
                new StructuredOutputValidator());
        UnavailableException error = assertThrows(UnavailableException.class,
                () -> broken.review(actor, "JAVA", "class Main {}", null));
        assertEquals("invalid_generation_output", error.code());
        assertThrows(IllegalArgumentException.class,
                () -> arena.review(actor, "JAVA", " ", null));
        assertThrows(IllegalArgumentException.class,
                () -> arena.hint(actor, "x".repeat(600), 1, "x".repeat(20001)));
    }

    @Test
    void importClientSucessoEFalhas() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://education");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        UUID imported = UUID.randomUUID();
        server.expect(requestTo("http://education/internal/v1/ai-drafts/import"))
                .andExpect(header("X-Service-Token", "token"))
                .andRespond(withSuccess("{\"importedId\":\"" + imported + "\"}",
                        MediaType.APPLICATION_JSON));
        var client = new EducationImportClient(builder.build(), "token");
        assertEquals(imported, client.importDraft(UUID.randomUUID(), UUID.randomUUID(), "QUIZ",
                "{\"title\":\"Q\"}", "[{\"correctIndex\":0}]"));
        server.verify();

        RestClient.Builder failing = RestClient.builder().baseUrl("http://education");
        MockRestServiceServer failingServer = MockRestServiceServer.bindTo(failing).build();
        failingServer.expect(requestTo("http://education/internal/v1/ai-drafts/import"))
                .andRespond(withServerError());
        var failingClient = new EducationImportClient(failing.build(), "token");
        UnavailableException error = assertThrows(UnavailableException.class, () ->
                failingClient.importDraft(UUID.randomUUID(), UUID.randomUUID(), "SUMMARY",
                        "{\"title\":\"S\"}", null));
        assertEquals("education_import_unavailable", error.code());
        assertThrows(UnavailableException.class, () ->
                new EducationImportClient(failing.build(), "").importDraft(UUID.randomUUID(),
                        UUID.randomUUID(), "SUMMARY", "{}", null));
    }

    @Test
    void validadorRejeitaVariacoesInvalidas() {
        StructuredOutputValidator validator = new StructuredOutputValidator();
        OfflineStructuredGenerator offline = new OfflineStructuredGenerator();
        assertThrows(StructuredOutputValidator.InvalidOutputException.class,
                () -> validator.validate(GenerationKind.QUIZ,
                        "{\"title\":\"Q\",\"questions\":[{\"stem\":\"s\","
                                + "\"options\":[\"a\"],\"correctIndex\":0,"
                                + "\"explanation\":\"e\"}]}"));
        assertThrows(StructuredOutputValidator.InvalidOutputException.class,
                () -> validator.validate(GenerationKind.QUIZ,
                        "{\"title\":\"Q\",\"questions\":[{\"stem\":\"s\","
                                + "\"options\":[\"a\",\"b\"],\"correctIndex\":5,"
                                + "\"explanation\":\"e\"}]}"));
        assertThrows(StructuredOutputValidator.InvalidOutputException.class,
                () -> validator.validateCodeReview("{\"summary\":\"s\"}"));
        assertThrows(StructuredOutputValidator.InvalidOutputException.class,
                () -> validator.validateHint("[]"));
        String review = offline.codeReview("PYTHON", "x = 1 # FIXME\n" + "y = 2\n".repeat(600));
        assertTrue(review.contains("FIXME"));
        assertTrue(offline.hint("x", 0).contains("hint"));
    }
}

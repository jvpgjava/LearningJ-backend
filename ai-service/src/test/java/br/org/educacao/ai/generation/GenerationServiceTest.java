package br.org.educacao.ai.generation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.org.educacao.ai.generation.application.port.out.EducationImportPort;
import br.org.educacao.ai.generation.application.port.out.GenerationStore;
import br.org.educacao.ai.generation.application.usecase.CodeArenaService;
import br.org.educacao.ai.generation.application.usecase.GenerationService;
import br.org.educacao.ai.generation.application.usecase.OfflineStructuredGenerator;
import br.org.educacao.ai.generation.application.usecase.StructuredOutputValidator;
import br.org.educacao.ai.generation.domain.model.GenerationJob;
import br.org.educacao.ai.generation.domain.model.GenerationKind;
import br.org.educacao.ai.generation.domain.model.JobStatus;
import br.org.educacao.ai.provider.adapters.out.ExtractiveFallbackProvider;
import br.org.educacao.ai.provider.application.port.out.ProviderPort;
import br.org.educacao.ai.quota.application.port.out.AiStore;
import br.org.educacao.ai.quota.application.usecase.QuotaService;
import br.org.educacao.ai.quota.domain.model.QuotaPolicy;
import br.org.educacao.ai.shared.application.port.out.AuthorizationPort;
import br.org.educacao.ai.shared.application.port.out.OutboxPort;
import br.org.educacao.ai.shared.domain.exception.ConflictException;
import br.org.educacao.ai.shared.domain.exception.ForbiddenException;
import br.org.educacao.ai.shared.domain.exception.NotFoundException;
import br.org.educacao.ai.tutor.FakeAiStore;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GenerationServiceTest {

    static class FakeGenerationStore implements GenerationStore {
        final Map<UUID, GenerationJob> jobs = new HashMap<>();

        public void save(GenerationJob job) {
            jobs.put(job.id(), job);
        }

        public void update(GenerationJob job) {
            jobs.put(job.id(), job);
        }

        public Optional<GenerationJob> findById(UUID id) {
            return Optional.ofNullable(jobs.get(id));
        }

        public Optional<GenerationJob> findByIdempotency(UUID ownerId, String key) {
            return jobs.values().stream()
                    .filter(j -> j.ownerId().equals(ownerId) && key.equals(j.idempotencyKey()))
                    .findFirst();
        }

        public List<GenerationJob> listByOwner(UUID ownerId, int limit) {
            return jobs.values().stream().filter(j -> j.ownerId().equals(ownerId))
                    .limit(limit).toList();
        }
    }

    private final UUID actor = UUID.randomUUID();
    private FakeGenerationStore store;
    private FakeAiStore usage;
    private List<String> events;
    private GenerationService service;
    private CodeArenaService arena;
    private UUID importedId;

    @BeforeEach
    void setUp() {
        store = new FakeGenerationStore();
        usage = new FakeAiStore();
        events = new ArrayList<>();
        AuthorizationPort authorization = (userId, action, scope, scopeId) ->
                userId.equals(actor);
        QuotaService quotas = mock(QuotaService.class);
        QuotaService.Reservation reservation = mock(QuotaService.Reservation.class);
        when(reservation.policy()).thenReturn(
                new QuotaPolicy(50000, 100, 2, 1024, Instant.EPOCH, null));
        when(quotas.reserve(any(), anyLong())).thenReturn(reservation);
        OutboxPort outbox = (aggregateId, type, eventType, payload) -> events.add(eventType);
        EducationImportPort educationImport = (actorId, jobId, kind, content, answerKey) -> {
            importedId = UUID.randomUUID();
            return importedId;
        };
        Executor direct = Runnable::run;
        service = new GenerationService(store, authorization, quotas, usage,
                new ExtractiveFallbackProvider(), new OfflineStructuredGenerator(),
                new StructuredOutputValidator(), educationImport, outbox, direct);
        arena = new CodeArenaService(authorization, quotas, usage,
                new ExtractiveFallbackProvider(), new OfflineStructuredGenerator(),
                new StructuredOutputValidator());
    }

    @Test
    void jobOfflineCompletaAguardandoRevisaoComEventosEUso() {
        GenerationJob created = service.create(actor, new GenerationService.CreateCommand(
                GenerationKind.CHALLENGE, "arrays", "EASY", "JAVA", "key-1"));
        GenerationJob done = service.get(actor, created.id());
        assertEquals(JobStatus.PENDING_REVIEW, done.status());
        assertTrue(done.fallback());
        assertEquals(OfflineStructuredGenerator.PROVIDER, done.provider());
        assertTrue(done.outputJson().contains("hiddenTests"));
        assertEquals(List.of("ai.generation.requested.v1", "ai.generation.completed.v1"), events);
        assertEquals(1, usage.usage.size());
    }

    @Test
    void idempotenciaRepeteMesmoJobEConflitaComOutroPedido() {
        GenerationJob first = service.create(actor, new GenerationService.CreateCommand(
                GenerationKind.SUMMARY, "frações", null, null, "key-2"));
        GenerationJob replay = service.create(actor, new GenerationService.CreateCommand(
                GenerationKind.SUMMARY, "frações", null, null, "key-2"));
        assertEquals(first.id(), replay.id());
        ConflictException conflict = assertThrows(ConflictException.class, () ->
                service.create(actor, new GenerationService.CreateCommand(
                        GenerationKind.SUMMARY, "decimais", null, null, "key-2")));
        assertEquals("idempotency_conflict", conflict.code());
    }

    @Test
    void revisaoHumanaAntesDaImportacaoEImportacaoIdempotente() {
        GenerationJob created = service.create(actor, new GenerationService.CreateCommand(
                GenerationKind.QUIZ, "frações", null, null, null));
        assertThrows(ConflictException.class, () -> service.importDraft(actor, created.id()));
        GenerationJob approved = service.review(actor, created.id(), true);
        assertEquals(JobStatus.APPROVED, approved.status());
        assertNotNull(approved.answerKeyJson());
        GenerationJob imported = service.importDraft(actor, created.id());
        assertEquals(JobStatus.IMPORTED, imported.status());
        assertEquals(importedId, imported.importedId());
        assertEquals(importedId, service.importDraft(actor, created.id()).importedId());
    }

    @Test
    void semPermissaoEJobDeOutroUsuarioSaoNegados() {
        UUID other = UUID.randomUUID();
        assertThrows(ForbiddenException.class, () -> service.create(other,
                new GenerationService.CreateCommand(GenerationKind.SUMMARY, "x", null, null,
                        null)));
        GenerationJob created = service.create(actor, new GenerationService.CreateCommand(
                GenerationKind.SUMMARY, "frações", null, null, null));
        assertThrows(ForbiddenException.class, () -> service.get(other, created.id()));
        assertThrows(NotFoundException.class, () -> service.get(actor, UUID.randomUUID()));
    }

    @Test
    void saidaInvalidaDoProvedorFalhaSemRascunho() {
        ProviderPort broken = new ProviderPort() {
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
                sink.onToken("{\"title\":\"sem schema\"}");
                return new ProviderResult("fake", "fake-1", 10, 10, false);
            }
        };
        AuthorizationPort authorization = (userId, action, scope, scopeId) -> true;
        QuotaService quotas = mock(QuotaService.class);
        QuotaService.Reservation reservation = mock(QuotaService.Reservation.class);
        when(reservation.policy()).thenReturn(
                new QuotaPolicy(50000, 100, 2, 1024, Instant.EPOCH, null));
        when(quotas.reserve(any(), anyLong())).thenReturn(reservation);
        GenerationService withBroken = new GenerationService(store, authorization, quotas, usage,
                broken, new OfflineStructuredGenerator(), new StructuredOutputValidator(),
                (a, j, k, c, key) -> UUID.randomUUID(),
                (id, type, event, payload) -> events.add(event), Runnable::run);
        GenerationJob created = withBroken.create(actor, new GenerationService.CreateCommand(
                GenerationKind.QUIZ, "frações", null, null, null));
        GenerationJob done = withBroken.get(actor, created.id());
        assertEquals(JobStatus.FAILED, done.status());
        assertEquals("invalid_generation_output", done.errorCode());
        assertEquals(null, done.outputJson());
    }

    @Test
    void dicasGraduaisERevisaoComPermissao() {
        CodeArenaService.ArenaResult hint = arena.hint(actor, "some os pares", 1, "class Main {}");
        assertTrue(hint.fallback());
        assertTrue(hint.contentJson().contains("hint"));
        assertThrows(IllegalArgumentException.class,
                () -> arena.hint(actor, "x", 4, null));
        CodeArenaService.ArenaResult review = arena.review(actor, "JAVA",
                "class Main { void f() { for (;;) { for (;;) {} } } }", "enunciado");
        assertTrue(review.contentJson().contains("summary"));
        assertThrows(ForbiddenException.class,
                () -> arena.review(UUID.randomUUID(), "JAVA", "class Main {}", null));
    }

    @Test
    void cancelamentoSoEmEstadosAtivos() {
        GenerationJob created = service.create(actor, new GenerationService.CreateCommand(
                GenerationKind.SUMMARY, "frações", null, null, null));
        assertThrows(ConflictException.class, () -> service.cancel(actor, created.id()));
        assertEquals(1, service.list(actor, 10).size());
        assertTrue(service.list(actor, 0).size() <= 1);
    }
}

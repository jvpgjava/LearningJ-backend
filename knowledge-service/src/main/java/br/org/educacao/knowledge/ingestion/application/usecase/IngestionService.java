package br.org.educacao.knowledge.ingestion.application.usecase;

import br.org.educacao.knowledge.embedding.application.port.out.EmbeddingPort;
import br.org.educacao.knowledge.ingestion.application.port.in.IngestionUseCase;
import br.org.educacao.knowledge.ingestion.application.port.out.DocumentParserPort;
import br.org.educacao.knowledge.ingestion.application.port.out.EducationMaterialPort;
import br.org.educacao.knowledge.ingestion.application.port.out.KnowledgeStore;
import br.org.educacao.knowledge.ingestion.application.port.out.MaterialContentPort;
import br.org.educacao.knowledge.ingestion.domain.model.Chunk;
import br.org.educacao.knowledge.ingestion.domain.model.DocumentState;
import br.org.educacao.knowledge.ingestion.domain.model.FailureCode;
import br.org.educacao.knowledge.ingestion.domain.model.IndexedDocument;
import br.org.educacao.knowledge.ingestion.domain.model.IngestionJob;
import br.org.educacao.knowledge.shared.application.port.out.CourseAccessPort;
import br.org.educacao.knowledge.shared.application.port.out.OutboxPort;
import br.org.educacao.knowledge.shared.domain.exception.NotFoundException;
import br.org.educacao.knowledge.shared.domain.exception.QuotaExceededException;
import br.org.educacao.knowledge.shared.domain.exception.UnavailableException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IngestionService implements IngestionUseCase {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);
    static final int CHUNK_WORDS = 500;
    static final int CHUNK_OVERLAP_WORDS = 60;
    static final int EMBED_BATCH = 32;
    static final int MAX_CHUNKS = 5000;
    static final int MAX_REINDEX_PER_HOUR = 3;

    private final KnowledgeStore store;
    private final EducationMaterialPort education;
    private final MaterialContentPort content;
    private final DocumentParserPort parser;
    private final EmbeddingPort embeddings;
    private final CourseAccessPort courseAccess;
    private final OutboxPort outbox;
    private final Executor executor;
    private final long maxContentBytes;

    @Autowired
    public IngestionService(KnowledgeStore store, EducationMaterialPort education,
                            MaterialContentPort content, DocumentParserPort parser,
                            EmbeddingPort embeddings, CourseAccessPort courseAccess,
                            OutboxPort outbox,
                            @Qualifier("ingestionExecutor") Executor executor,
                            @Value("${knowledge.ingestion.max-content-bytes:26214400}")
                            long maxContentBytes) {
        this.store = store;
        this.education = education;
        this.content = content;
        this.parser = parser;
        this.embeddings = embeddings;
        this.courseAccess = courseAccess;
        this.outbox = outbox;
        this.executor = executor;
        this.maxContentBytes = maxContentBytes;
    }

    @Override
    @Transactional
    public Optional<IngestionJob> receiveValidated(UUID eventId, UUID materialId,
                                                   UUID organizationId) {
        if (eventId != null && store.inboxContains(eventId)) {
            return store.findLatestJob(materialId);
        }
        EducationMaterialPort.MaterialAccess access = education.access(materialId);
        if (!access.isValidatedAndEligible()) {
            recordInbox(eventId, "education.material.validated.v1", materialId);
            log.info("material {} não elegível para indexação: {}", materialId, access.status());
            return Optional.empty();
        }
        Optional<IngestionJob> active = store.findActiveJob(materialId);
        if (active.isPresent()) {
            recordInbox(eventId, "education.material.validated.v1", materialId);
            return active;
        }
        Optional<IndexedDocument> latest = store.findLatestDocument(materialId);
        if (latest.isPresent() && latest.get().state() == DocumentState.INDEXED
                && latest.get().checksum().equals(access.checksumSha256())
                && embeddings.modelVersion().equals(latest.get().modelVersion())) {
            recordInbox(eventId, "education.material.validated.v1", materialId);
            return store.findLatestJob(materialId);
        }
        IngestionJob job = createJob(access, organizationId, latest);
        recordInbox(eventId, "education.material.validated.v1", materialId);
        return Optional.of(processJob(job.id()));
    }

    @Override
    @Transactional
    public void receiveRevoked(UUID eventId, UUID materialId) {
        if (eventId != null && store.inboxContains(eventId)) {
            return;
        }
        store.revokeMaterial(materialId);
        store.deleteChunksOfRevoked();
        recordInbox(eventId, "education.material.revoked.v1", materialId);
    }

    @Override
    @Transactional
    public IngestionJob processJob(UUID jobId) {
        IngestionJob job = store.findJob(jobId)
                .orElseThrow(() -> new NotFoundException("job não encontrado"));
        if (job.status() == DocumentState.INDEXED || job.status() == DocumentState.REVOKED) {
            return job;
        }
        if (job.attempt() >= IngestionJob.MAX_ATTEMPTS) {
            return job;
        }
        IndexedDocument document = store.findDocument(job.materialId(), job.revision())
                .orElseThrow(() -> new NotFoundException("documento não encontrado"));
        if (document.state() == DocumentState.REVOKED) {
            IngestionJob revoked = job.withStatus(DocumentState.REVOKED, job.attempt(),
                    FailureCode.REVOKED);
            store.updateJob(revoked);
            return revoked;
        }
        int attempt = job.attempt() + 1;
        job = job.withStatus(DocumentState.EXTRACTING, attempt, null);
        store.updateJob(job);
        store.updateDocument(document.withState(DocumentState.EXTRACTING, null,
                document.chunkCount(), document.modelVersion()));
        try {
            EducationMaterialPort.MaterialAccess access = education.access(job.materialId());
            if (!access.isValidatedAndEligible()) {
                return fail(job, document, "REVOKED".equals(access.status())
                        ? FailureCode.REVOKED : FailureCode.NOT_ELIGIBLE);
            }
            if (!access.checksumSha256().equals(document.checksum())) {
                return fail(job, document, FailureCode.CHECKSUM_MISMATCH);
            }
            if (access.sizeBytes() > maxContentBytes) {
                return fail(job, document, FailureCode.CONTENT_TOO_LARGE);
            }
            byte[] bytes = content.fetch(access.storageKey(), maxContentBytes);
            if (!sha256(bytes).equals(document.checksum())) {
                return fail(job, document, FailureCode.CHECKSUM_MISMATCH);
            }
            List<DocumentParserPort.ParsedSection> sections =
                    parser.parse(bytes, access.mimeType(), access.fileName());
            List<Chunk> chunks = chunk(job, sections);
            if (chunks.isEmpty()) {
                return fail(job, document, FailureCode.EMPTY_DOCUMENT);
            }
            job = job.withStatus(DocumentState.EMBEDDING, attempt, null);
            store.updateJob(job);
            store.updateDocument(document.withState(DocumentState.EMBEDDING, null,
                    document.chunkCount(), document.modelVersion()));
            List<float[]> vectors = embedAll(chunks);
            IndexedDocument current = store.findDocument(job.materialId(), job.revision())
                    .orElseThrow(() -> new NotFoundException("documento não encontrado"));
            if (current.state() == DocumentState.REVOKED) {
                IngestionJob revoked = job.withStatus(DocumentState.REVOKED, attempt,
                        FailureCode.REVOKED);
                store.updateJob(revoked);
                return revoked;
            }
            store.upsertEmbeddingModel(embeddings.modelVersion(), embeddings.dimension(),
                    embeddings.modelChecksum());
            store.replaceChunks(job.materialId(), job.revision(), chunks, vectors,
                    embeddings.modelVersion());
            IndexedDocument indexed = current.withState(DocumentState.INDEXED, null,
                    chunks.size(), embeddings.modelVersion());
            store.updateDocument(indexed);
            deleteOlderRevisionChunks(indexed);
            IngestionJob done = job.withStatus(DocumentState.INDEXED, attempt, null);
            store.updateJob(done);
            outbox.publish(job.materialId(), "material", "knowledge.document.indexed.v1",
                    "{\"materialId\":\"" + job.materialId() + "\",\"revision\":"
                            + job.revision() + ",\"courseId\":\"" + job.courseId()
                            + "\",\"status\":\"INDEXED\",\"chunkCount\":" + chunks.size()
                            + ",\"modelVersion\":\"" + embeddings.modelVersion() + "\"}");
            return done;
        } catch (DocumentParserPort.UnsupportedFormatException e) {
            return fail(job, document, FailureCode.UNSUPPORTED_FORMAT);
        } catch (DocumentParserPort.CorruptFileException e) {
            return fail(job, document, FailureCode.CORRUPT_FILE);
        } catch (EmbeddingFailedException e) {
            return fail(job, document, FailureCode.EMBEDDING_FAILED);
        } catch (UnavailableException e) {
            return fail(job, document, FailureCode.CONTENT_UNAVAILABLE);
        } catch (IllegalArgumentException e) {
            return fail(job, document, FailureCode.CONTENT_TOO_LARGE);
        }
    }

    @Override
    public IndexStatus indexStatus(UUID actorId, UUID materialId) {
        EducationMaterialPort.MaterialAccess access = education.access(materialId);
        requireCanEdit(actorId, access);
        Optional<IndexedDocument> document = store.findLatestDocument(materialId);
        Optional<IngestionJob> job = store.findLatestJob(materialId);
        if (document.isEmpty()) {
            return new IndexStatus(materialId, access.courseId(), null, "NOT_INDEXED",
                    job.map(j -> j.status().name()).orElse(null),
                    job.map(IngestionJob::attempt).orElse(null),
                    job.map(IngestionJob::failureCode).orElse(null), 0, null, null);
        }
        IndexedDocument doc = document.get();
        return new IndexStatus(materialId, doc.courseId(), doc.revision(), doc.state().name(),
                job.map(j -> j.status().name()).orElse(null),
                job.map(IngestionJob::attempt).orElse(null),
                doc.failureCode() != null ? doc.failureCode()
                        : job.map(IngestionJob::failureCode).orElse(null),
                doc.chunkCount(), doc.modelVersion(), doc.updatedAt());
    }

    @Override
    @Transactional
    public IngestionJob reindex(UUID actorId, UUID materialId) {
        EducationMaterialPort.MaterialAccess access = education.access(materialId);
        requireCanEdit(actorId, access);
        if (!access.isValidatedAndEligible()) {
            throw new NotFoundException("material não elegível para indexação");
        }
        Optional<IngestionJob> active = store.findActiveJob(materialId);
        if (active.isPresent()) {
            return active.get();
        }
        if (store.countJobsSince(materialId, Instant.now().minus(Duration.ofHours(1)))
                >= MAX_REINDEX_PER_HOUR) {
            throw new QuotaExceededException("limite de reindexações por hora excedido");
        }
        IngestionJob job = createJob(access, null, store.findLatestDocument(materialId));
        executor.execute(() -> {
            try {
                processJob(job.id());
            } catch (Exception e) {
                log.warn("falha ao processar job de reindexação {}: {}", job.id(), e.toString());
            }
        });
        return job;
    }

    @Override
    public IngestionMetrics metrics() {
        Long age = store.oldestActiveJobCreatedAt()
                .map(created -> Duration.between(created, Instant.now()).getSeconds())
                .orElse(null);
        return new IngestionMetrics(store.jobCountsByStatus(),
                store.countDocumentsByState(DocumentState.INDEXED),
                store.countDocumentsByState(DocumentState.REVOKED), age);
    }

    @Override
    public int retryFailedJobs() {
        int retried = 0;
        for (IngestionJob job : store.listFailedJobs(50)) {
            if (job.attempt() < IngestionJob.MAX_ATTEMPTS
                    && FailureCode.isRetryable(job.failureCode())) {
                processJob(job.id());
                retried++;
            }
        }
        return retried;
    }

    @Override
    @Transactional
    public int cleanupRevoked() {
        return store.deleteChunksOfRevoked();
    }

    private IngestionJob createJob(EducationMaterialPort.MaterialAccess access,
                                   UUID organizationId, Optional<IndexedDocument> latest) {
        int revision;
        if (latest.isPresent() && latest.get().checksum().equals(access.checksumSha256())) {
            revision = latest.get().revision();
            IndexedDocument doc = latest.get();
            store.updateDocument(new IndexedDocument(doc.materialId(), revision, access.courseId(),
                    organizationId != null ? organizationId : doc.organizationId(),
                    access.ownerId(), doc.checksum(), access.storageKey(), access.mimeType(),
                    access.license(), DocumentState.RECEIVED, null, doc.chunkCount(),
                    doc.modelVersion(), doc.createdAt(), Instant.now()));
        } else {
            revision = store.nextRevision(access.materialId());
            Instant now = Instant.now();
            store.saveDocument(new IndexedDocument(access.materialId(), revision,
                    access.courseId(), organizationId, access.ownerId(),
                    access.checksumSha256(), access.storageKey(), access.mimeType(),
                    access.license(), DocumentState.RECEIVED, null, 0, null, now, now));
        }
        Instant now = Instant.now();
        IngestionJob job = new IngestionJob(UUID.randomUUID(), access.materialId(), revision,
                access.courseId(), DocumentState.RECEIVED, 0, null, now, now);
        store.saveJob(job);
        return job;
    }

    private void requireCanEdit(UUID actorId, EducationMaterialPort.MaterialAccess access) {
        boolean canEdit = actorId.equals(access.ownerId())
                || courseAccess.check(actorId, access.courseId(), null).canEdit();
        if (!canEdit) {
            throw new NotFoundException("material não encontrado");
        }
    }

    private IngestionJob fail(IngestionJob job, IndexedDocument document, String failureCode) {
        DocumentState state = FailureCode.REVOKED.equals(failureCode)
                ? DocumentState.REVOKED : DocumentState.FAILED;
        IngestionJob failed = job.withStatus(state, job.attempt(), failureCode);
        store.updateJob(failed);
        store.updateDocument(document.withState(state, failureCode, 0, document.modelVersion()));
        if (state == DocumentState.REVOKED) {
            store.deleteChunks(job.materialId(), job.revision());
        }
        log.info("job {} material {} falhou: {}", job.id(), job.materialId(), failureCode);
        return failed;
    }

    private void deleteOlderRevisionChunks(IndexedDocument indexed) {
        for (int revision = 1; revision < indexed.revision(); revision++) {
            store.deleteChunks(indexed.materialId(), revision);
        }
    }

    private List<float[]> embedAll(List<Chunk> chunks) {
        List<float[]> vectors = new ArrayList<>(chunks.size());
        for (int from = 0; from < chunks.size(); from += EMBED_BATCH) {
            List<Chunk> batch = chunks.subList(from, Math.min(from + EMBED_BATCH, chunks.size()));
            List<float[]> embedded;
            try {
                embedded = embeddings.embed(batch.stream().map(Chunk::text).toList());
            } catch (RuntimeException e) {
                throw new EmbeddingFailedException();
            }
            if (embedded == null || embedded.size() != batch.size()) {
                throw new EmbeddingFailedException();
            }
            for (float[] vector : embedded) {
                validateVector(vector);
                vectors.add(vector);
            }
        }
        return vectors;
    }

    private void validateVector(float[] vector) {
        if (vector == null || vector.length != embeddings.dimension()) {
            throw new EmbeddingFailedException();
        }
        for (float value : vector) {
            if (!Float.isFinite(value)) {
                throw new EmbeddingFailedException();
            }
        }
    }

    static List<Chunk> chunk(IngestionJob job, List<DocumentParserPort.ParsedSection> sections) {
        List<Chunk> chunks = new ArrayList<>();
        int ordinal = 0;
        for (DocumentParserPort.ParsedSection section : sections) {
            String[] words = section.text().trim().split("\\s+");
            if (words.length == 1 && words[0].isBlank()) {
                continue;
            }
            int from = 0;
            while (from < words.length && chunks.size() < MAX_CHUNKS) {
                int to = Math.min(from + CHUNK_WORDS, words.length);
                String text = String.join(" ", List.of(words).subList(from, to));
                chunks.add(new Chunk(UUID.randomUUID(), job.materialId(), job.revision(),
                        ordinal++, section.locator(), text));
                if (to == words.length) {
                    break;
                }
                from = to - CHUNK_OVERLAP_WORDS;
            }
        }
        return chunks;
    }

    private void recordInbox(UUID eventId, String eventType, UUID materialId) {
        if (eventId != null) {
            store.recordInbox(eventId, eventType, materialId);
        }
    }

    static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static class EmbeddingFailedException extends RuntimeException {
    }

    static String sha256(String text) {
        return sha256(text.getBytes(StandardCharsets.UTF_8));
    }
}

package br.org.educacao.knowledge.ingestion;

import br.org.educacao.knowledge.ingestion.application.port.out.KnowledgeStore;
import br.org.educacao.knowledge.ingestion.domain.model.Chunk;
import br.org.educacao.knowledge.ingestion.domain.model.DocumentState;
import br.org.educacao.knowledge.ingestion.domain.model.IndexedDocument;
import br.org.educacao.knowledge.ingestion.domain.model.IngestionJob;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class FakeKnowledgeStore implements KnowledgeStore {

    public final Map<String, IndexedDocument> documents = new HashMap<>();
    public final Map<UUID, IngestionJob> jobs = new HashMap<>();
    public final List<ChunkCandidate> candidates = new ArrayList<>();
    public final Set<UUID> inbox = new HashSet<>();
    public final Map<String, String> models = new HashMap<>();

    private static String key(UUID materialId, int revision) {
        return materialId + ":" + revision;
    }

    @Override
    public boolean inboxContains(UUID eventId) {
        return inbox.contains(eventId);
    }

    @Override
    public void recordInbox(UUID eventId, String eventType, UUID aggregateId) {
        inbox.add(eventId);
    }

    @Override
    public Optional<IndexedDocument> findLatestDocument(UUID materialId) {
        return documents.values().stream()
                .filter(d -> d.materialId().equals(materialId))
                .max(Comparator.comparingInt(IndexedDocument::revision));
    }

    @Override
    public Optional<IndexedDocument> findDocument(UUID materialId, int revision) {
        return Optional.ofNullable(documents.get(key(materialId, revision)));
    }

    @Override
    public int nextRevision(UUID materialId) {
        return findLatestDocument(materialId).map(d -> d.revision() + 1).orElse(1);
    }

    @Override
    public void saveDocument(IndexedDocument document) {
        documents.put(key(document.materialId(), document.revision()), document);
    }

    @Override
    public void updateDocument(IndexedDocument document) {
        saveDocument(document);
    }

    @Override
    public Optional<IngestionJob> findJob(UUID jobId) {
        return Optional.ofNullable(jobs.get(jobId));
    }

    @Override
    public Optional<IngestionJob> findActiveJob(UUID materialId) {
        return jobs.values().stream()
                .filter(j -> j.materialId().equals(materialId) && j.isActive())
                .max(Comparator.comparing(IngestionJob::createdAt));
    }

    @Override
    public Optional<IngestionJob> findLatestJob(UUID materialId) {
        return jobs.values().stream()
                .filter(j -> j.materialId().equals(materialId))
                .max(Comparator.comparing(IngestionJob::createdAt));
    }

    @Override
    public void saveJob(IngestionJob job) {
        jobs.put(job.id(), job);
    }

    @Override
    public void updateJob(IngestionJob job) {
        jobs.put(job.id(), job);
    }

    @Override
    public long countJobsSince(UUID materialId, Instant since) {
        return jobs.values().stream()
                .filter(j -> j.materialId().equals(materialId)
                        && !j.createdAt().isBefore(since))
                .count();
    }

    @Override
    public List<IngestionJob> listFailedJobs(int limit) {
        return jobs.values().stream()
                .filter(j -> j.status() == DocumentState.FAILED)
                .limit(limit).toList();
    }

    @Override
    public void replaceChunks(UUID materialId, int revision, List<Chunk> chunks,
                              List<float[]> embeddings, String modelVersion) {
        deleteChunks(materialId, revision);
        IndexedDocument doc = findDocument(materialId, revision).orElseThrow();
        for (int i = 0; i < chunks.size(); i++) {
            candidates.add(new ChunkCandidate(chunks.get(i), doc.courseId(),
                    doc.organizationId(), embeddings.get(i), modelVersion));
        }
    }

    @Override
    public void deleteChunks(UUID materialId, int revision) {
        candidates.removeIf(c -> c.chunk().materialId().equals(materialId)
                && c.chunk().revision() == revision);
    }

    @Override
    public int deleteChunksOfRevoked() {
        int before = candidates.size();
        candidates.removeIf(c -> findDocument(c.chunk().materialId(), c.chunk().revision())
                .map(d -> d.state() == DocumentState.REVOKED).orElse(false));
        return before - candidates.size();
    }

    @Override
    public int revokeMaterial(UUID materialId) {
        int affected = 0;
        for (IndexedDocument doc : List.copyOf(documents.values())) {
            if (doc.materialId().equals(materialId) && doc.state() != DocumentState.REVOKED) {
                saveDocument(doc.withState(DocumentState.REVOKED, "REVOKED", 0,
                        doc.modelVersion()));
                affected++;
            }
        }
        for (IngestionJob job : List.copyOf(jobs.values())) {
            if (job.materialId().equals(materialId) && job.isActive()) {
                updateJob(job.withStatus(DocumentState.REVOKED, job.attempt(), "REVOKED"));
            }
        }
        return affected;
    }

    @Override
    public List<ChunkCandidate> listCandidates(UUID courseId, UUID organizationId) {
        return candidates.stream()
                .filter(c -> c.courseId().equals(courseId))
                .filter(c -> organizationId == null
                        ? c.organizationId() == null
                        : organizationId.equals(c.organizationId()))
                .filter(c -> findDocument(c.chunk().materialId(), c.chunk().revision())
                        .map(d -> d.state() == DocumentState.INDEXED).orElse(false))
                .filter(c -> {
                    int maxIndexed = documents.values().stream()
                            .filter(d -> d.materialId().equals(c.chunk().materialId())
                                    && d.state() == DocumentState.INDEXED)
                            .mapToInt(IndexedDocument::revision).max().orElse(-1);
                    return c.chunk().revision() == maxIndexed;
                })
                .toList();
    }

    @Override
    public Map<String, Long> jobCountsByStatus() {
        Map<String, Long> counts = new HashMap<>();
        jobs.values().forEach(j -> counts.merge(j.status().name(), 1L, Long::sum));
        return counts;
    }

    @Override
    public long countDocumentsByState(DocumentState state) {
        return documents.values().stream().filter(d -> d.state() == state).count();
    }

    @Override
    public Optional<Instant> oldestActiveJobCreatedAt() {
        return jobs.values().stream().filter(IngestionJob::isActive)
                .map(IngestionJob::createdAt).min(Comparator.naturalOrder());
    }

    @Override
    public void upsertEmbeddingModel(String modelVersion, int dimension, String checksum) {
        models.put(modelVersion, dimension + ":" + checksum);
    }
}

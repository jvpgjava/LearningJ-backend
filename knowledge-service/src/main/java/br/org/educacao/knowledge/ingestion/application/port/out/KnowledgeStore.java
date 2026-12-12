package br.org.educacao.knowledge.ingestion.application.port.out;

import br.org.educacao.knowledge.ingestion.domain.model.Chunk;
import br.org.educacao.knowledge.ingestion.domain.model.DocumentState;
import br.org.educacao.knowledge.ingestion.domain.model.IndexedDocument;
import br.org.educacao.knowledge.ingestion.domain.model.IngestionJob;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface KnowledgeStore {

    record ChunkCandidate(Chunk chunk, UUID courseId, UUID organizationId, float[] embedding,
                          String modelVersion) {
    }

    boolean inboxContains(UUID eventId);

    void recordInbox(UUID eventId, String eventType, UUID aggregateId);

    Optional<IndexedDocument> findLatestDocument(UUID materialId);

    Optional<IndexedDocument> findDocument(UUID materialId, int revision);

    int nextRevision(UUID materialId);

    void saveDocument(IndexedDocument document);

    void updateDocument(IndexedDocument document);

    Optional<IngestionJob> findJob(UUID jobId);

    Optional<IngestionJob> findActiveJob(UUID materialId);

    Optional<IngestionJob> findLatestJob(UUID materialId);

    void saveJob(IngestionJob job);

    void updateJob(IngestionJob job);

    long countJobsSince(UUID materialId, Instant since);

    List<IngestionJob> listFailedJobs(int limit);

    void replaceChunks(UUID materialId, int revision, List<Chunk> chunks,
                       List<float[]> embeddings, String modelVersion);

    void deleteChunks(UUID materialId, int revision);

    int deleteChunksOfRevoked();

    /** Marca documentos REVOKED e jobs ativos REVOKED; retorna documentos afetados. */
    int revokeMaterial(UUID materialId);

    List<ChunkCandidate> listCandidates(UUID courseId, UUID organizationId);

    Map<String, Long> jobCountsByStatus();

    long countDocumentsByState(DocumentState state);

    Optional<Instant> oldestActiveJobCreatedAt();

    void upsertEmbeddingModel(String modelVersion, int dimension, String checksum);
}

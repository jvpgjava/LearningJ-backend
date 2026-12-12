package br.org.educacao.knowledge.retrieval.application.usecase;

import br.org.educacao.knowledge.embedding.application.port.out.EmbeddingPort;
import br.org.educacao.knowledge.ingestion.application.port.out.EducationMaterialPort;
import br.org.educacao.knowledge.ingestion.application.port.out.KnowledgeStore;
import br.org.educacao.knowledge.retrieval.application.port.in.RetrievalUseCase;
import br.org.educacao.knowledge.shared.application.port.out.CourseAccessPort;
import br.org.educacao.knowledge.shared.domain.exception.ForbiddenException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Busca híbrida exata (cosseno + sobreposição lexical) sobre candidatos já
 * filtrados por curso/organização/estado no store. Autorização é conferida
 * antes da recuperação e cada material retornado é revalidado na fonte
 * (education-service): falha de qualquer autoridade não libera contexto.
 */
@Service
public class RetrievalService implements RetrievalUseCase {

    static final int MAX_TOP_K = 20;
    static final double MIN_COSINE_WITHOUT_LEXICAL = 0.35;

    private final KnowledgeStore store;
    private final EmbeddingPort embeddings;
    private final CourseAccessPort courseAccess;
    private final EducationMaterialPort education;

    public RetrievalService(KnowledgeStore store, EmbeddingPort embeddings,
                            CourseAccessPort courseAccess, EducationMaterialPort education) {
        this.store = store;
        this.embeddings = embeddings;
        this.courseAccess = courseAccess;
        this.education = education;
    }

    @Override
    public RetrievalResult retrieve(UUID actorId, UUID courseId, UUID lessonId,
                                    UUID organizationId, String query, int topK) {
        if (query == null || query.isBlank() || query.length() > 2000) {
            throw new IllegalArgumentException("query obrigatória com até 2000 caracteres");
        }
        int limit = Math.max(1, Math.min(topK, MAX_TOP_K));
        CourseAccessPort.CourseAccess access = courseAccess.check(actorId, courseId, lessonId);
        if (!access.allowed() || (lessonId != null && !access.lessonBelongsToCourse())) {
            throw new ForbiddenException("sem acesso ao conteúdo deste curso");
        }
        float[] queryVector = embeddings.embed(List.of(query)).get(0);
        Set<String> queryTokens = tokens(query);
        List<Scored> scored = new ArrayList<>();
        for (KnowledgeStore.ChunkCandidate candidate
                : store.listCandidates(courseId, organizationId)) {
            if (!embeddings.modelVersion().equals(candidate.modelVersion())) {
                continue;
            }
            double cosine = cosine(queryVector, candidate.embedding());
            double lexical = lexicalOverlap(queryTokens, tokens(candidate.chunk().text()));
            if (lexical == 0 && cosine < MIN_COSINE_WITHOUT_LEXICAL) {
                continue;
            }
            double score = 0.6 * Math.max(0, cosine) + 0.4 * lexical;
            if (score > 0) {
                scored.add(new Scored(candidate, score));
            }
        }
        scored.sort(Comparator.comparingDouble(Scored::score).reversed());
        List<RetrievedChunk> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Map<UUID, Boolean> materialValid = new HashMap<>();
        for (Scored entry : scored) {
            if (result.size() >= limit) {
                break;
            }
            var chunk = entry.candidate().chunk();
            String dedupeKey = chunk.materialId() + "|" + chunk.locator();
            if (!seen.add(dedupeKey)) {
                continue;
            }
            boolean valid = materialValid.computeIfAbsent(chunk.materialId(),
                    id -> education.access(id).isValidatedAndEligible());
            if (!valid) {
                continue;
            }
            result.add(new RetrievedChunk(chunk.id(), chunk.materialId(), chunk.revision(),
                    courseId, chunk.locator(), chunk.text(),
                    Math.round(entry.score() * 10000.0) / 10000.0));
        }
        return new RetrievalResult(courseId, List.copyOf(result));
    }

    private record Scored(KnowledgeStore.ChunkCandidate candidate, double score) {
    }

    static double cosine(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length || a.length == 0) {
            return 0;
        }
        double dot = 0;
        double normA = 0;
        double normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            normA += (double) a[i] * a[i];
            normB += (double) b[i] * b[i];
        }
        if (normA == 0 || normB == 0) {
            return 0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    static Set<String> tokens(String text) {
        String normalized = Normalizer.normalize(text.toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        Set<String> tokens = new HashSet<>();
        for (String token : normalized.split("[^a-z0-9]+")) {
            if (token.length() >= 3) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    static double lexicalOverlap(Set<String> queryTokens, Set<String> chunkTokens) {
        if (queryTokens.isEmpty()) {
            return 0;
        }
        long hits = queryTokens.stream().filter(chunkTokens::contains).count();
        return (double) hits / queryTokens.size();
    }
}

package br.org.educacao.knowledge.embedding.adapters.out;

import br.org.educacao.knowledge.embedding.application.port.out.EmbeddingPort;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * Embedding determinístico offline para desenvolvimento e testes.
 * NÃO é modelo semântico nem ONNX: qualidade de recuperação não é
 * comparável. Produção deve usar provider=onnx (application-prod.yml).
 */
public class DeterministicHashEmbeddingAdapter implements EmbeddingPort {

    public static final String MODEL_VERSION = "deterministic-hash-v1";
    public static final int DIMENSION = 384;

    @Override
    public String modelVersion() {
        return MODEL_VERSION;
    }

    @Override
    public int dimension() {
        return DIMENSION;
    }

    @Override
    public String modelChecksum() {
        return sha256(MODEL_VERSION + ":" + DIMENSION);
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        List<float[]> result = new ArrayList<>(texts.size());
        for (String text : texts) {
            result.add(embedOne(text));
        }
        return result;
    }

    private float[] embedOne(String text) {
        float[] vector = new float[DIMENSION];
        String normalized = Normalizer.normalize(
                        text == null ? "" : text.toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        for (String token : normalized.split("[^a-z0-9]+")) {
            if (token.isBlank()) {
                continue;
            }
            byte[] hash = digest(token);
            int index = Math.floorMod(
                    (hash[0] & 0xff) << 8 | (hash[1] & 0xff), DIMENSION);
            vector[index] += (hash[2] & 1) == 0 ? 1.0f : -1.0f;
        }
        double norm = 0;
        for (float value : vector) {
            norm += (double) value * value;
        }
        if (norm == 0) {
            vector[0] = 1.0f;
            return vector;
        }
        float scale = (float) (1.0 / Math.sqrt(norm));
        for (int i = 0; i < vector.length; i++) {
            vector[i] *= scale;
        }
        return vector;
    }

    private static byte[] digest(String token) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static String sha256(String text) {
        return HexFormat.of().formatHex(digest(text));
    }
}

package br.org.educacao.education.challenge.application.usecase;

import br.org.educacao.education.challenge.domain.model.ChallengeVersion;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Valida o conteúdo completo do desafio (manual ou importado da IA).
 * Linguagens em allowlist: somente JAVA nesta fase (R03 adiciona uma
 * por vez, com versão fixa e gate próprio).
 */
@Component
public class ChallengeContentParser {

    public static final Set<String> ALLOWED_LANGUAGES = Set.of("JAVA");
    private static final Set<String> DIFFICULTIES = Set.of("EASY", "MEDIUM", "HARD");

    private final ObjectMapper mapper = new ObjectMapper();

    public ChallengeVersion parse(UUID challengeId, int version, UUID createdBy, JsonNode content,
                                  Integer timeLimitMs, Integer memoryLimitMb,
                                  Integer maxCodeBytes) {
        if (content == null || !content.isObject()) {
            throw new IllegalArgumentException("conteúdo do desafio obrigatório");
        }
        String difficulty = text(content, "difficulty", 16);
        if (!DIFFICULTIES.contains(difficulty)) {
            throw new IllegalArgumentException("dificuldade inválida");
        }
        JsonNode starter = content.get("starterCode");
        if (starter == null || !starter.isObject() || starter.isEmpty()) {
            throw new IllegalArgumentException("starterCode obrigatório");
        }
        starter.properties().forEach(entry -> {
            if (!ALLOWED_LANGUAGES.contains(entry.getKey())) {
                throw new IllegalArgumentException(
                        "linguagem fora da allowlist: " + entry.getKey());
            }
            if (!entry.getValue().isTextual() || entry.getValue().asString().isBlank()
                    || entry.getValue().asString().length() > 20000) {
                throw new IllegalArgumentException("starterCode inválido");
            }
        });
        JsonNode solution = content.get("referenceSolution");
        if (solution == null || !solution.isObject()
                || !ALLOWED_LANGUAGES.contains(text(solution, "language", 16))) {
            throw new IllegalArgumentException("referenceSolution fora da allowlist");
        }
        text(solution, "code", 50000);
        return new ChallengeVersion(UUID.randomUUID(), challengeId, version,
                text(content, "title", 300), difficulty,
                json(textArray(content, "tags", 1, 10)),
                json(textArray(content, "objectives", 1, 10)),
                text(content, "statement", 20000),
                json(textArray(content, "constraints", 1, 20)),
                text(content, "inputContract", 5000), text(content, "outputContract", 5000),
                json(items(content, "examples", 1, 10, "input", "output")),
                json(starter), json(solution),
                json(items(content, "publicTests", 1, 50, "name", "input", "expectedOutput")),
                json(items(content, "hiddenTests", 1, 100, "name", "input", "expectedOutput")),
                text(content, "expectedComplexity", 200),
                json(textArray(content, "hints", 1, 10)),
                text(content, "rationale", 5000),
                limit(timeLimitMs, 2000, 100, 10000, "timeLimitMs"),
                limit(memoryLimitMb, 256, 16, 1024, "memoryLimitMb"),
                limit(maxCodeBytes, 65536, 1024, 262144, "maxCodeBytes"),
                createdBy, Instant.now());
    }

    private int limit(Integer value, int fallback, int min, int max, String field) {
        int resolved = value == null ? fallback : value;
        if (resolved < min || resolved > max) {
            throw new IllegalArgumentException(field + " fora dos limites");
        }
        return resolved;
    }

    private String text(JsonNode node, String field, int maxLength) {
        JsonNode value = node.get(field);
        if (value == null || !value.isTextual() || value.asString().isBlank()
                || value.asString().length() > maxLength) {
            throw new IllegalArgumentException("campo obrigatório inválido: " + field);
        }
        return value.asString();
    }

    private JsonNode array(JsonNode node, String field, int min, int max) {
        JsonNode value = node.get(field);
        if (value == null || !value.isArray() || value.size() < min || value.size() > max) {
            throw new IllegalArgumentException("lista inválida: " + field);
        }
        return value;
    }

    private JsonNode textArray(JsonNode node, String field, int min, int max) {
        JsonNode value = array(node, field, min, max);
        value.forEach(item -> {
            if (!item.isTextual() || item.asString().isBlank()
                    || item.asString().length() > 2000) {
                throw new IllegalArgumentException("item inválido em " + field);
            }
        });
        return value;
    }

    private JsonNode items(JsonNode node, String field, int min, int max, String... fields) {
        JsonNode value = array(node, field, min, max);
        value.forEach(item -> {
            if (!item.isObject()) {
                throw new IllegalArgumentException("item inválido em " + field);
            }
            for (String required : fields) {
                JsonNode fieldValue = item.get(required);
                if (fieldValue == null || !fieldValue.isTextual()
                        || fieldValue.asString().length() > 20000
                        || (!"input".equals(required) && fieldValue.asString().isBlank())) {
                    throw new IllegalArgumentException(
                            "campo obrigatório inválido: " + field + "." + required);
                }
            }
        });
        return value;
    }

    private String json(JsonNode node) {
        return mapper.writeValueAsString(node);
    }
}

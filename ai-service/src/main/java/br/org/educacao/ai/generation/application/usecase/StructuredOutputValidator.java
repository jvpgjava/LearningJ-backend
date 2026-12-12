package br.org.educacao.ai.generation.application.usecase;

import br.org.educacao.ai.generation.domain.model.GenerationKind;
import java.util.Set;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Valida a saída estruturada do modelo contra o schema de cada tipo.
 * Saída inválida nunca vira rascunho: o job falha com
 * {@code invalid_generation_output}. O gabarito de questões é separado
 * do conteúdo e guardado à parte.
 */
@Component
public class StructuredOutputValidator {

    public static class InvalidOutputException extends RuntimeException {
        public InvalidOutputException(String message) {
            super(message);
        }
    }

    public record Validated(String contentJson, String answerKeyJson) {
    }

    private static final Set<String> DIFFICULTIES = Set.of("EASY", "MEDIUM", "HARD");
    private final ObjectMapper mapper = new ObjectMapper();

    public Validated validate(GenerationKind kind, String rawJson) {
        JsonNode root = parse(rawJson);
        if (!root.isObject()) {
            throw new InvalidOutputException("saída não é um objeto JSON");
        }
        ObjectNode node = (ObjectNode) root;
        return switch (kind) {
            case QUIZ -> validateQuiz(node);
            case LESSON_DRAFT -> {
                requireText(node, "title", 300);
                requireTextArray(node, "objectives", 1, 20);
                requireItems(node, "sections", 1, 30, "heading", "body");
                requireText(node, "summary", 5000);
                yield plain(node);
            }
            case FLASHCARDS -> {
                requireText(node, "title", 300);
                requireItems(node, "cards", 1, 50, "front", "back");
                yield plain(node);
            }
            case SUMMARY -> {
                requireText(node, "title", 300);
                requireText(node, "summary", 20000);
                requireTextArray(node, "keyPoints", 1, 30);
                yield plain(node);
            }
            case STUDY_PLAN -> {
                requireText(node, "title", 300);
                requireItems(node, "steps", 1, 30, "title", "description");
                yield plain(node);
            }
            case CHALLENGE -> validateChallenge(node);
        };
    }

    public String validateCodeReview(String rawJson) {
        JsonNode root = parse(rawJson);
        if (!root.isObject()) {
            throw new InvalidOutputException("revisão não é um objeto JSON");
        }
        ObjectNode node = (ObjectNode) root;
        requireText(node, "summary", 5000);
        requireTextArray(node, "issues", 0, 20);
        requireTextArray(node, "suggestions", 0, 20);
        requireText(node, "complexity", 200);
        return write(node);
    }

    public String validateHint(String rawJson) {
        JsonNode root = parse(rawJson);
        if (!root.isObject()) {
            throw new InvalidOutputException("dica não é um objeto JSON");
        }
        ObjectNode node = (ObjectNode) root;
        requireText(node, "hint", 2000);
        if (node.has("hiddenTests") || node.has("referenceSolution") || node.has("solution")) {
            throw new InvalidOutputException("dica não pode conter testes ocultos nem solução");
        }
        return write(node);
    }

    private Validated validateQuiz(ObjectNode node) {
        requireText(node, "title", 300);
        JsonNode questions = requireArray(node, "questions", 1, 20);
        ArrayNode answerKey = mapper.createArrayNode();
        int index = 0;
        for (JsonNode question : questions) {
            if (!question.isObject()) {
                throw new InvalidOutputException("questão inválida");
            }
            ObjectNode item = (ObjectNode) question;
            requireText(item, "stem", 5000);
            JsonNode options = requireArray(item, "options", 2, 6);
            for (JsonNode option : options) {
                if (!option.isTextual() || option.asString().isBlank()) {
                    throw new InvalidOutputException("alternativa inválida");
                }
            }
            JsonNode correct = item.get("correctIndex");
            if (correct == null || !correct.isIntegralNumber()
                    || correct.asInt() < 0 || correct.asInt() >= options.size()) {
                throw new InvalidOutputException("gabarito fora das alternativas");
            }
            requireText(item, "explanation", 5000);
            ObjectNode key = mapper.createObjectNode();
            key.put("index", index++);
            key.put("correctIndex", correct.asInt());
            key.put("explanation", item.get("explanation").asString());
            answerKey.add(key);
            item.remove("correctIndex");
            item.remove("explanation");
        }
        return new Validated(write(node), write(answerKey));
    }

    private Validated validateChallenge(ObjectNode node) {
        requireText(node, "title", 300);
        String difficulty = requireText(node, "difficulty", 16);
        if (!DIFFICULTIES.contains(difficulty)) {
            throw new InvalidOutputException("dificuldade inválida");
        }
        requireTextArray(node, "tags", 1, 10);
        requireTextArray(node, "objectives", 1, 10);
        requireText(node, "statement", 20000);
        requireTextArray(node, "constraints", 1, 20);
        requireText(node, "inputContract", 5000);
        requireText(node, "outputContract", 5000);
        requireItems(node, "examples", 1, 10, "input", "output");
        JsonNode starter = node.get("starterCode");
        if (starter == null || !starter.isObject() || starter.isEmpty()) {
            throw new InvalidOutputException("starterCode ausente");
        }
        starter.forEach(code -> {
            if (!code.isTextual() || code.asString().isBlank()
                    || code.asString().length() > 20000) {
                throw new InvalidOutputException("starterCode inválido");
            }
        });
        JsonNode solution = node.get("referenceSolution");
        if (solution == null || !solution.isObject()) {
            throw new InvalidOutputException("referenceSolution ausente");
        }
        requireText((ObjectNode) solution, "language", 32);
        requireText((ObjectNode) solution, "code", 50000);
        requireItems(node, "publicTests", 1, 50, "name", "input", "expectedOutput");
        requireItems(node, "hiddenTests", 1, 100, "name", "input", "expectedOutput");
        requireText(node, "expectedComplexity", 200);
        requireTextArray(node, "hints", 1, 10);
        requireText(node, "rationale", 5000);
        return plain(node);
    }

    private Validated plain(ObjectNode node) {
        return new Validated(write(node), null);
    }

    private JsonNode parse(String rawJson) {
        if (rawJson == null || rawJson.isBlank() || rawJson.length() > 200_000) {
            throw new InvalidOutputException("saída vazia ou grande demais");
        }
        String text = rawJson.strip();
        if (text.startsWith("```")) {
            int firstNewline = text.indexOf('\n');
            int lastFence = text.lastIndexOf("```");
            if (firstNewline < 0 || lastFence <= firstNewline) {
                throw new InvalidOutputException("bloco de código malformado");
            }
            text = text.substring(firstNewline + 1, lastFence).strip();
        }
        try {
            return mapper.readTree(text);
        } catch (Exception e) {
            throw new InvalidOutputException("saída não é JSON válido");
        }
    }

    private String write(JsonNode node) {
        return mapper.writeValueAsString(node);
    }

    private String requireText(ObjectNode node, String field, int maxLength) {
        JsonNode value = node.get(field);
        if (value == null || !value.isTextual() || value.asString().isBlank()
                || value.asString().length() > maxLength) {
            throw new InvalidOutputException("campo obrigatório inválido: " + field);
        }
        return value.asString();
    }

    private JsonNode requireArray(ObjectNode node, String field, int min, int max) {
        JsonNode value = node.get(field);
        if (value == null || !value.isArray() || value.size() < min || value.size() > max) {
            throw new InvalidOutputException("lista inválida: " + field);
        }
        return value;
    }

    private void requireTextArray(ObjectNode node, String field, int min, int max) {
        for (JsonNode item : requireArray(node, field, min, max)) {
            if (!item.isTextual() || item.asString().isBlank() || item.asString().length() > 2000) {
                throw new InvalidOutputException("item inválido em " + field);
            }
        }
    }

    private void requireItems(ObjectNode node, String field, int min, int max, String... fields) {
        for (JsonNode item : requireArray(node, field, min, max)) {
            if (!item.isObject()) {
                throw new InvalidOutputException("item inválido em " + field);
            }
            for (String required : fields) {
                JsonNode value = item.get(required);
                if (value == null || !value.isTextual()
                        || ("input".equals(required) ? value.asString().length() > 10000
                                : value.asString().isBlank() || value.asString().length() > 20000)) {
                    throw new InvalidOutputException(
                            "campo obrigatório inválido: " + field + "." + required);
                }
            }
        }
    }
}

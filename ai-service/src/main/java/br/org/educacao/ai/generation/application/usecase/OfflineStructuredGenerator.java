package br.org.educacao.ai.generation.application.usecase;

import br.org.educacao.ai.generation.domain.model.GenerationKind;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Gerador offline determinístico e rotulado ({@code fallback:true}):
 * monta rascunhos estruturados a partir de moldes originais quando
 * nenhum provedor real está configurado pelo operador. Nunca é
 * apresentado como saída de modelo generativo.
 */
@Component
public class OfflineStructuredGenerator {

    public static final String PROVIDER = "offline-structured";
    public static final String MODEL = "none";

    private final ObjectMapper mapper = new ObjectMapper();

    public String generate(GenerationKind kind, String topic, String difficulty, String language) {
        ObjectNode root = switch (kind) {
            case QUIZ -> quiz(topic);
            case LESSON_DRAFT -> lesson(topic);
            case FLASHCARDS -> flashcards(topic);
            case SUMMARY -> summary(topic);
            case STUDY_PLAN -> studyPlan(topic);
            case CHALLENGE -> challenge(topic, difficulty, language);
        };
        return mapper.writeValueAsString(root);
    }

    public String codeReview(String language, String code) {
        ObjectNode root = mapper.createObjectNode();
        root.put("summary", "Revisão offline determinística (sem modelo): análise estrutural "
                + "básica do código " + language + " enviado.");
        ArrayNode issues = root.putArray("issues");
        ArrayNode suggestions = root.putArray("suggestions");
        if (code.length() > 4000) {
            issues.add("Código longo (" + code.length() + " caracteres): considere extrair funções.");
        }
        if (code.contains("TODO") || code.contains("FIXME")) {
            issues.add("Há marcadores TODO/FIXME pendentes.");
        }
        long loops = code.lines().filter(line -> line.contains("for ") || line.contains("for(")
                || line.contains("while ") || line.contains("while(")).count();
        if (loops >= 2) {
            suggestions.add("Mais de um laço detectado: verifique se há aninhamento quadrático.");
        }
        if (!code.contains("class ") && "JAVA".equalsIgnoreCase(language)) {
            issues.add("Nenhuma classe declarada para código Java.");
        }
        suggestions.add("Cubra casos de borda (entrada vazia, valores extremos) com testes.");
        suggestions.add("Nomeie variáveis pelo papel no problema, não pela posição.");
        root.put("complexity", loops >= 2 ? "possivelmente O(n^2) pelos laços detectados"
                : "sem evidência de custo quadrático na análise estrutural");
        return mapper.writeValueAsString(root);
    }

    public String hint(String statement, int level) {
        String[] hints = {
                "Releia o enunciado e identifique exatamente o que a entrada entrega e o que a "
                        + "saída exige; escreva um exemplo pequeno à mão antes de codar.",
                "Pense na estrutura de dados que torna cada passo barato: o que você precisa "
                        + "consultar ou acumular enquanto percorre a entrada?",
                "Monte a solução em duas passadas: primeiro a leitura e a preparação, depois o "
                        + "cálculo principal; teste com o menor caso válido e com um caso extremo."
        };
        ObjectNode root = mapper.createObjectNode();
        root.put("hint", hints[Math.min(Math.max(level, 1), 3) - 1]);
        root.put("level", level);
        return mapper.writeValueAsString(root);
    }

    private ObjectNode quiz(String topic) {
        ObjectNode root = mapper.createObjectNode();
        root.put("title", "Questões sobre " + topic + " (rascunho offline)");
        ArrayNode questions = root.putArray("questions");
        addQuestion(questions, "Qual é a ideia central de " + topic + "?",
                new String[]{"Aplicar o conceito ao problema certo, com justificativa",
                        "Decorar definições sem uso", "Evitar exemplos", "Ignorar casos de borda"},
                0, "O conceito só se fixa quando aplicado com justificativa e casos de borda.");
        addQuestion(questions, "Ao estudar " + topic + ", qual prática revela lacunas mais cedo?",
                new String[]{"Reler o material passivamente",
                        "Resolver exercícios e conferir o gabarito depois da tentativa",
                        "Pular os exemplos", "Estudar só na véspera"},
                1, "Tentativa ativa com conferência posterior expõe lacunas de forma mensurável.");
        addQuestion(questions, "Um erro comum ao aplicar " + topic + " é:",
                new String[]{"Testar com exemplos pequenos",
                        "Assumir que o primeiro caso representa todos os casos",
                        "Registrar o raciocínio", "Revisar definições"},
                1, "Generalizar a partir de um único caso ignora entradas extremas.");
        return root;
    }

    private void addQuestion(ArrayNode questions, String stem, String[] options, int correct,
                             String explanation) {
        ObjectNode question = questions.addObject();
        question.put("stem", stem);
        ArrayNode opts = question.putArray("options");
        for (String option : options) {
            opts.add(option);
        }
        question.put("correctIndex", correct);
        question.put("explanation", explanation);
    }

    private ObjectNode lesson(String topic) {
        ObjectNode root = mapper.createObjectNode();
        root.put("title", "Aula: " + topic + " (rascunho offline)");
        ArrayNode objectives = root.putArray("objectives");
        objectives.add("Explicar a ideia central de " + topic + " com as próprias palavras");
        objectives.add("Aplicar " + topic + " em um exemplo guiado");
        ArrayNode sections = root.putArray("sections");
        section(sections, "Abertura", "Apresente um problema concreto que motive " + topic
                + " antes de qualquer definição formal.");
        section(sections, "Conceito", "Defina os termos de " + topic
                + ", mostre um exemplo resolvido passo a passo e um contraexemplo.");
        section(sections, "Prática", "Proponha um exercício curto sobre " + topic
                + " e corrija coletivamente os erros mais comuns.");
        root.put("summary", "Rascunho de aula sobre " + topic
                + " gerado offline; revise e complete com o material do curso antes de usar.");
        return root;
    }

    private void section(ArrayNode sections, String heading, String body) {
        ObjectNode item = sections.addObject();
        item.put("heading", heading);
        item.put("body", body);
    }

    private ObjectNode flashcards(String topic) {
        ObjectNode root = mapper.createObjectNode();
        root.put("title", "Flashcards de " + topic + " (rascunho offline)");
        ArrayNode cards = root.putArray("cards");
        card(cards, "Qual é a ideia central de " + topic + "?",
                "Aplicar o conceito ao problema certo, justificando cada passo.");
        card(cards, "Qual erro evitar em " + topic + "?",
                "Generalizar a partir de um único exemplo sem testar casos de borda.");
        card(cards, "Como verificar se aprendeu " + topic + "?",
                "Resolver um exercício novo sem consultar o material e conferir depois.");
        return root;
    }

    private void card(ArrayNode cards, String front, String back) {
        ObjectNode item = cards.addObject();
        item.put("front", front);
        item.put("back", back);
    }

    private ObjectNode summary(String topic) {
        ObjectNode root = mapper.createObjectNode();
        root.put("title", "Resumo de " + topic + " (rascunho offline)");
        root.put("summary", "Resumo estrutural sobre " + topic
                + ": conceito central, aplicação típica e erros comuns. "
                + "Complete com as fontes do curso na revisão humana.");
        ArrayNode points = root.putArray("keyPoints");
        points.add("Conceito central de " + topic + " e quando ele se aplica");
        points.add("Exemplo guiado e contraexemplo");
        points.add("Casos de borda e erros frequentes");
        return root;
    }

    private ObjectNode studyPlan(String topic) {
        ObjectNode root = mapper.createObjectNode();
        root.put("title", "Plano de estudo: " + topic + " (rascunho offline)");
        ArrayNode steps = root.putArray("steps");
        step(steps, 1, "Fundamentos", "Ler o material introdutório de " + topic
                + " e anotar dúvidas.", 60);
        step(steps, 2, "Exemplos guiados", "Refazer os exemplos de " + topic
                + " sem olhar a solução.", 90);
        step(steps, 3, "Exercícios", "Resolver uma lista curta sobre " + topic
                + " e revisar os erros.", 120);
        step(steps, 4, "Revisão espaçada", "Revisitar flashcards de " + topic
                + " após alguns dias.", 30);
        return root;
    }

    private void step(ArrayNode steps, int order, String title, String description, int minutes) {
        ObjectNode item = steps.addObject();
        item.put("order", order);
        item.put("title", title);
        item.put("description", description);
        item.put("estimatedMinutes", minutes);
    }

    private ObjectNode challenge(String topic, String difficulty, String language) {
        String level = difficulty == null ? "EASY" : difficulty;
        String lang = language == null ? "JAVA" : language;
        ObjectNode root = mapper.createObjectNode();
        root.put("title", "Soma dos pares da feira (" + topic + ")");
        root.put("difficulty", level);
        ArrayNode tags = root.putArray("tags");
        tags.add("arrays");
        tags.add("loops");
        ArrayNode objectives = root.putArray("objectives");
        objectives.add("Percorrer uma lista uma única vez acumulando um resultado");
        objectives.add("Tratar entrada vazia e números negativos");
        root.put("statement", "Uma feira registra os preços (inteiros, em centavos) dos itens "
                + "vendidos em um dia. Alguns registros são estornos (valores negativos). "
                + "Calcule a soma apenas dos valores pares e positivos, ignorando os demais. "
                + "Tema solicitado: " + topic + ".");
        ArrayNode constraints = root.putArray("constraints");
        constraints.add("0 <= n <= 100000");
        constraints.add("-10^9 <= valor <= 10^9");
        root.put("inputContract", "Primeira linha: n. Segunda linha: n inteiros separados por espaço.");
        root.put("outputContract", "Um único inteiro: a soma dos valores pares e positivos.");
        ArrayNode examples = root.putArray("examples");
        example(examples, "5\n1 2 3 4 -6", "6", "Pares positivos: 2 e 4; soma 6.");
        example(examples, "0\n", "0", "Sem itens, a soma é zero.");
        ObjectNode starter = root.putObject("starterCode");
        starter.put(lang, "import java.util.Scanner;\n\npublic class Main {\n"
                + "    public static void main(String[] args) {\n"
                + "        Scanner in = new Scanner(System.in);\n"
                + "        // leia n e os valores, some os pares positivos\n"
                + "    }\n}\n");
        ObjectNode solution = root.putObject("referenceSolution");
        solution.put("language", lang);
        solution.put("code", "import java.util.Scanner;\n\npublic class Main {\n"
                + "    public static void main(String[] args) {\n"
                + "        Scanner in = new Scanner(System.in);\n"
                + "        int n = in.hasNextInt() ? in.nextInt() : 0;\n"
                + "        long sum = 0;\n"
                + "        for (int i = 0; i < n && in.hasNextLong(); i++) {\n"
                + "            long v = in.nextLong();\n"
                + "            if (v > 0 && v % 2 == 0) { sum += v; }\n"
                + "        }\n"
                + "        System.out.println(sum);\n"
                + "    }\n}\n");
        ArrayNode publicTests = root.putArray("publicTests");
        test(publicTests, "exemplo-1", "5\n1 2 3 4 -6", "6");
        test(publicTests, "vazio", "0\n", "0");
        ArrayNode hiddenTests = root.putArray("hiddenTests");
        test(hiddenTests, "so-impares", "3\n1 3 5", "0");
        test(hiddenTests, "negativos-pares", "3\n-2 -4 8", "8");
        test(hiddenTests, "valores-grandes", "2\n1000000000 999999998", "1999999998");
        root.put("expectedComplexity", "O(n) tempo, O(1) memória extra");
        ArrayNode hints = root.putArray("hints");
        hints.add("Um único laço basta: decida item a item se ele entra na soma.");
        hints.add("Um valor entra se for positivo e o resto da divisão por 2 for zero.");
        hints.add("Use um acumulador de 64 bits: a soma pode passar do limite de 32 bits.");
        root.put("rationale", "Desafio original gerado offline (molde determinístico, sem modelo): "
                + "exige filtro com duas condições e cuidado com overflow. "
                + "Solução e testes precisam passar pelo runner antes de publicar.");
        return root;
    }

    private void example(ArrayNode examples, String input, String output, String explanation) {
        ObjectNode item = examples.addObject();
        item.put("input", input);
        item.put("output", output);
        item.put("explanation", explanation);
    }

    private void test(ArrayNode tests, String name, String input, String expectedOutput) {
        ObjectNode item = tests.addObject();
        item.put("name", name);
        item.put("input", input);
        item.put("expectedOutput", expectedOutput);
    }
}

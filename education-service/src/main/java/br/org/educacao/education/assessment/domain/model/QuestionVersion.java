package br.org.educacao.education.assessment.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Versão imutável de uma questão. Editar a questão cria outra versão;
 * tentativas antigas continuam apontando para a versão que responderam.
 */
public record QuestionVersion(UUID id, UUID questionId, int version, String statement,
                              List<AnswerOption> options, Instant createdAt) {

    public QuestionVersion {
        if (statement == null || statement.isBlank() || statement.length() > 10000) {
            throw new IllegalArgumentException("enunciado inválido");
        }
        options = options == null ? List.of() : List.copyOf(options);
    }

    /** Valida as opções conforme o tipo. O gabarito vive só aqui, nunca em DTO público. */
    public static void validateOptions(QuestionType type, List<AnswerOption> options) {
        List<AnswerOption> opts = options == null ? List.of() : options;
        switch (type) {
            case ESSAY -> {
                if (!opts.isEmpty()) {
                    throw new IllegalArgumentException("questão discursiva não tem opções");
                }
            }
            case TRUE_FALSE -> {
                if (opts.size() != 2) {
                    throw new IllegalArgumentException("verdadeiro/falso exige 2 opções");
                }
                requireExactlyOneCorrect(opts);
            }
            case SINGLE_CHOICE -> {
                if (opts.size() < 2) {
                    throw new IllegalArgumentException("múltipla escolha exige ao menos 2 opções");
                }
                requireExactlyOneCorrect(opts);
            }
            case MULTIPLE_CHOICE -> {
                if (opts.size() < 2) {
                    throw new IllegalArgumentException("múltiplas respostas exige ao menos 2 opções");
                }
                if (opts.stream().noneMatch(AnswerOption::correct)) {
                    throw new IllegalArgumentException("ao menos uma opção correta é exigida");
                }
            }
        }
    }

    private static void requireExactlyOneCorrect(List<AnswerOption> opts) {
        if (opts.stream().filter(AnswerOption::correct).count() != 1) {
            throw new IllegalArgumentException("exatamente uma opção correta é exigida");
        }
    }
}

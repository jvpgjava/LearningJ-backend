package br.org.educacao.education.assessment.domain.model;

import java.util.UUID;

public record AnswerOption(UUID id, String text, boolean correct, int position) {

    public AnswerOption {
        if (text == null || text.isBlank() || text.length() > 2000) {
            throw new IllegalArgumentException("texto da opção inválido");
        }
    }
}

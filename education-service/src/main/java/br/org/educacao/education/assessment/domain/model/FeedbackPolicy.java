package br.org.educacao.education.assessment.domain.model;

/** O que o aluno vê depois de enviar: nada, só a nota, ou nota + gabarito. */
public enum FeedbackPolicy {
    NONE,
    SCORE_ONLY,
    FULL
}

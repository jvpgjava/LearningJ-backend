package br.org.educacao.education.assessment.domain.service;

import br.org.educacao.education.assessment.domain.model.AnswerOption;
import br.org.educacao.education.assessment.domain.model.AttemptAnswer;
import br.org.educacao.education.assessment.domain.model.QuestionType;
import br.org.educacao.education.assessment.domain.model.QuestionVersion;
import br.org.educacao.education.assessment.domain.model.QuizQuestion;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Correção automática no servidor. Discursiva não tem nota automática (null). */
public final class AttemptGrader {

    private AttemptGrader() {
    }

    public static Double autoScore(QuestionType type, QuestionVersion version,
                                   AttemptAnswer answer) {
        return switch (type) {
            case ESSAY -> null;
            case SINGLE_CHOICE, TRUE_FALSE -> {
                UUID correct = version.options().stream().filter(AnswerOption::correct)
                        .map(AnswerOption::id).findFirst().orElse(null);
                yield answer.selectedOptionIds().size() == 1
                        && answer.selectedOptionIds().get(0).equals(correct) ? 1.0 : 0.0;
            }
            case MULTIPLE_CHOICE -> {
                Set<UUID> correct = version.options().stream().filter(AnswerOption::correct)
                        .map(AnswerOption::id).collect(Collectors.toSet());
                long right = answer.selectedOptionIds().stream().filter(correct::contains).count();
                long wrong = answer.selectedOptionIds().size() - right;
                double fraction = correct.isEmpty() ? 0.0
                        : (right - wrong) / (double) correct.size();
                yield Math.max(0.0, Math.min(1.0, fraction));
            }
        };
    }

    /** Nota total 0..100 ponderada por pontos; null se alguma questão aguarda correção manual. */
    public static Double totalScore(List<QuizQuestion> questions, List<AttemptAnswer> answers) {
        double weighted = 0.0;
        double totalPoints = 0.0;
        for (QuizQuestion question : questions) {
            AttemptAnswer answer = answers.stream()
                    .filter(a -> a.questionId().equals(question.questionId())).findFirst()
                    .orElse(null);
            Double effective = answer == null ? null : answer.effectiveScore();
            if (effective == null) {
                return null;
            }
            weighted += effective * question.points();
            totalPoints += question.points();
        }
        return totalPoints == 0 ? 0.0 : weighted / totalPoints * 100.0;
    }
}

package br.org.educacao.education.assessment.domain.service;

import br.org.educacao.education.assessment.domain.model.AnswerOption;
import br.org.educacao.education.assessment.domain.model.QuestionVersion;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Randomização determinística por tentativa: mesma semente (quiz + aluno +
 * número da tentativa) produz sempre a mesma ordem de questões e de opções.
 */
public final class QuizRandomizer {

    private QuizRandomizer() {
    }

    public static long seed(UUID quizId, UUID userId, int attemptNumber) {
        return quizId.getMostSignificantBits() * 31L
                + userId.getLeastSignificantBits() * 17L + attemptNumber;
    }

    public static List<UUID> shuffleQuestions(List<UUID> questionIds, long seed) {
        List<UUID> shuffled = new ArrayList<>(questionIds);
        java.util.Collections.shuffle(shuffled, new Random(seed));
        return shuffled;
    }

    public static Map<UUID, List<UUID>> shuffleOptions(
            List<QuestionVersion> versions, long seed) {
        Map<UUID, List<UUID>> order = new LinkedHashMap<>();
        for (QuestionVersion version : versions) {
            List<UUID> options = new ArrayList<>(version.options().stream()
                    .map(AnswerOption::id).toList());
            java.util.Collections.shuffle(options,
                    new Random(seed ^ version.questionId().getMostSignificantBits()));
            order.put(version.questionId(), options);
        }
        return order;
    }
}

package br.org.educacao.education.adapters.in.web.v1.dto.response;

import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.AttemptView;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.QuestionView;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.QuizView;
import br.org.educacao.education.assessment.domain.model.AnswerOption;
import br.org.educacao.education.assessment.domain.model.AttemptAnswer;
import br.org.educacao.education.assessment.domain.model.AttemptStatus;
import br.org.educacao.education.assessment.domain.model.FeedbackPolicy;
import br.org.educacao.education.assessment.domain.model.Grade;
import br.org.educacao.education.assessment.domain.model.QuestionVersion;
import br.org.educacao.education.assessment.domain.model.Quiz;
import br.org.educacao.education.assessment.domain.model.Rubric;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * DTOs de avaliação. O gabarito (correct) só aparece nas respostas do
 * criador; a resposta do aluno nunca inclui `correct` antes da política
 * de feedback permitir, e nunca inclui o gabarito de questão discursiva.
 */
public final class AssessmentResponses {

    private AssessmentResponses() {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OptionResponse(UUID id, String text, Boolean correct, int position) {
    }

    public record QuestionResponse(UUID id, UUID courseId, String title, String type,
                                   int currentVersion, String statement,
                                   List<OptionResponse> options) {

        public static QuestionResponse creatorFrom(QuestionView view) {
            QuestionVersion version = view.currentVersion();
            return new QuestionResponse(view.question().id(), view.question().courseId(),
                    view.question().title(), view.question().type().name(),
                    view.question().currentVersion(), version.statement(),
                    version.options().stream()
                            .map(o -> new OptionResponse(o.id(), o.text(), o.correct(),
                                    o.position()))
                            .toList());
        }
    }

    public record QuizQuestionResponse(UUID questionId, UUID questionVersionId, int position,
                                       double points, String title, String type,
                                       String statement, List<OptionResponse> options) {
    }

    public record QuizResponse(UUID id, UUID courseId, String title, String description,
                               double passingScore, Integer durationMinutes,
                               Integer maxAttempts, String feedbackPolicy, String status,
                               List<QuizQuestionResponse> questions) {

        public static QuizResponse creatorFrom(QuizView view) {
            return new QuizResponse(view.quiz().id(), view.quiz().courseId(),
                    view.quiz().title(), view.quiz().description(),
                    view.quiz().passingScore(), view.quiz().durationMinutes(),
                    view.quiz().maxAttempts(), view.quiz().feedbackPolicy().name(),
                    view.quiz().status().name(),
                    view.questions().stream().map(q -> {
                        QuestionView detail = view.questionDetails().stream()
                                .filter(d -> d.question().id().equals(q.questionId()))
                                .findFirst().orElseThrow();
                        return new QuizQuestionResponse(q.questionId(),
                                q.questionVersionId(), q.position(), q.points(),
                                detail.question().title(),
                                detail.question().type().name(),
                                detail.currentVersion().statement(),
                                detail.currentVersion().options().stream()
                                        .map(o -> new OptionResponse(o.id(), o.text(),
                                                o.correct(), o.position()))
                                        .toList());
                    }).toList());
        }
    }

    public record QuizSummaryResponse(UUID id, UUID courseId, String title, String description,
                                      double passingScore, Integer durationMinutes,
                                      Integer maxAttempts, String feedbackPolicy,
                                      String status, int questionCount) {

        public static QuizSummaryResponse from(Quiz quiz, int questionCount) {
            return new QuizSummaryResponse(quiz.id(), quiz.courseId(), quiz.title(),
                    quiz.description(), quiz.passingScore(), quiz.durationMinutes(),
                    quiz.maxAttempts(), quiz.feedbackPolicy().name(),
                    quiz.status().name(), questionCount);
        }
    }

    public record AttemptQuestionResponse(UUID questionId, int position, double points,
                                          String statement, String type,
                                          List<OptionResponse> options) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AttemptAnswerResponse(UUID questionId, List<UUID> selectedOptionIds,
                                        String answerText, Boolean correct, Double score,
                                        String feedback) {
    }

    public record AttemptResponse(UUID id, UUID quizId, int attemptNumber, String status,
                                  Instant startedAt, Instant submittedAt, Double score,
                                  Boolean passed, boolean late, boolean manualPending,
                                  List<AttemptQuestionResponse> questions,
                                  List<AttemptAnswerResponse> answers) {

        /** Visão do aluno: gabarito e notas por questão só com FULL após correção. */
        public static AttemptResponse studentFrom(AttemptView view, FeedbackPolicy policy) {
            var attempt = view.attempt();
            boolean showDetail = policy == FeedbackPolicy.FULL
                    && attempt.status() == AttemptStatus.GRADED;
            boolean showScore = policy != FeedbackPolicy.NONE
                    && attempt.status() == AttemptStatus.GRADED;
            List<AttemptQuestionResponse> questions = orderedQuestions(view);
            Map<UUID, AttemptAnswer> byQuestion = view.answers().stream()
                    .collect(java.util.stream.Collectors.toMap(AttemptAnswer::questionId, a -> a));
            List<AttemptAnswerResponse> answers = questions.stream()
                    .map(q -> {
                        AttemptAnswer answer = byQuestion.get(q.questionId());
                        if (answer == null) {
                            return new AttemptAnswerResponse(q.questionId(), List.of(), null,
                                    null, null, null);
                        }
                        Boolean correct = null;
                        Double score = null;
                        if (showDetail) {
                            correct = answer.effectiveScore() != null
                                    && answer.effectiveScore() == 1.0;
                            score = answer.effectiveScore();
                        }
                        return new AttemptAnswerResponse(answer.questionId(),
                                answer.selectedOptionIds(), answer.answerText(), correct,
                                score, showDetail ? answer.feedback() : null);
                    }).toList();
            return new AttemptResponse(attempt.id(), attempt.quizId(),
                    attempt.attemptNumber(), attempt.status().name(), attempt.startedAt(),
                    attempt.submittedAt(), showScore ? attempt.score() : null,
                    showScore ? attempt.passed() : null, attempt.late(),
                    attempt.status() == AttemptStatus.SUBMITTED, questions, answers);
        }

        /** Visão do criador: gabarito e notas sempre visíveis. */
        public static AttemptResponse creatorFrom(AttemptView view) {
            var attempt = view.attempt();
            List<AttemptQuestionResponse> questions = orderedQuestions(view);
            Map<UUID, AttemptAnswer> byQuestion = view.answers().stream()
                    .collect(java.util.stream.Collectors.toMap(AttemptAnswer::questionId, a -> a));
            List<AttemptAnswerResponse> answers = questions.stream()
                    .map(q -> {
                        AttemptAnswer answer = byQuestion.get(q.questionId());
                        if (answer == null) {
                            return new AttemptAnswerResponse(q.questionId(), List.of(), null,
                                    null, null, null);
                        }
                        Boolean correct = answer.effectiveScore() != null
                                && answer.effectiveScore() == 1.0;
                        return new AttemptAnswerResponse(answer.questionId(),
                                answer.selectedOptionIds(), answer.answerText(), correct,
                                answer.effectiveScore(), answer.feedback());
                    }).toList();
            return new AttemptResponse(attempt.id(), attempt.quizId(),
                    attempt.attemptNumber(), attempt.status().name(), attempt.startedAt(),
                    attempt.submittedAt(), attempt.score(), attempt.passed(), attempt.late(),
                    attempt.status() == AttemptStatus.SUBMITTED, questions, answers);
        }

        private static List<AttemptQuestionResponse> orderedQuestions(AttemptView view) {
            var attempt = view.attempt();
            Map<UUID, QuestionView> byId = view.questionDetails().stream()
                    .collect(java.util.stream.Collectors.toMap(
                            d -> d.question().id(), d -> d));
            Map<UUID, Double> points = view.questions().stream()
                    .collect(java.util.stream.Collectors.toMap(
                            br.org.educacao.education.assessment.domain.model.QuizQuestion::questionId,
                            br.org.educacao.education.assessment.domain.model.QuizQuestion::points));
            Map<UUID, Integer> positions = view.questions().stream()
                    .collect(java.util.stream.Collectors.toMap(
                            br.org.educacao.education.assessment.domain.model.QuizQuestion::questionId,
                            br.org.educacao.education.assessment.domain.model.QuizQuestion::position));
            return attempt.questionOrder().stream()
                    .map(questionId -> {
                        QuestionView detail = byId.get(questionId);
                        List<UUID> order = attempt.optionOrder().getOrDefault(questionId,
                                detail.currentVersion().options().stream()
                                        .map(AnswerOption::id).toList());
                        List<OptionResponse> options = order.stream()
                                .map(optionId -> detail.currentVersion().options().stream()
                                        .filter(o -> o.id().equals(optionId)).findFirst()
                                        .orElseThrow())
                                .map(o -> new OptionResponse(o.id(), o.text(), null,
                                        o.position()))
                                .toList();
                        return new AttemptQuestionResponse(questionId,
                                positions.getOrDefault(questionId, 0),
                                points.getOrDefault(questionId, 1.0),
                                detail.currentVersion().statement(),
                                detail.question().type().name(), options);
                    }).toList();
        }
    }

    public record RubricResponse(UUID id, UUID quizId, String title,
                                 List<CriterionResponse> criteria) {

        public record CriterionResponse(UUID id, String title, double maxScore,
                                        String description) {
        }

        public static RubricResponse from(Rubric rubric) {
            return new RubricResponse(rubric.id(), rubric.quizId(), rubric.title(),
                    rubric.criteria().stream()
                            .map(c -> new CriterionResponse(c.id(), c.title(), c.maxScore(),
                                    c.description()))
                            .toList());
        }
    }

    public record GradeResponse(UUID attemptId, UUID graderId, double score, boolean passed,
                                String feedback, Map<UUID, Double> rubricScores,
                                Instant gradedAt) {

        public static GradeResponse from(Grade grade) {
            return new GradeResponse(grade.attemptId(), grade.graderId(), grade.score(),
                    grade.passed(), grade.feedback(), grade.rubricScores(),
                    grade.gradedAt());
        }
    }
}

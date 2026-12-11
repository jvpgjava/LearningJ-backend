package br.org.educacao.education.assessment.application.port.in;

import br.org.educacao.education.assessment.domain.model.AnswerOption;
import br.org.educacao.education.assessment.domain.model.Attempt;
import br.org.educacao.education.assessment.domain.model.AttemptAnswer;
import br.org.educacao.education.assessment.domain.model.FeedbackPolicy;
import br.org.educacao.education.assessment.domain.model.Grade;
import br.org.educacao.education.assessment.domain.model.Question;
import br.org.educacao.education.assessment.domain.model.QuestionType;
import br.org.educacao.education.assessment.domain.model.QuestionVersion;
import br.org.educacao.education.assessment.domain.model.Quiz;
import br.org.educacao.education.assessment.domain.model.QuizQuestion;
import br.org.educacao.education.assessment.domain.model.Rubric;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface AssessmentUseCase {

    record CreateQuestionCommand(String title, String statement, QuestionType type,
                                 List<AnswerOption> options) {
    }

    record UpdateQuestionCommand(String title, String statement,
                                 List<AnswerOption> options) {
    }

    record CreateQuizCommand(String title, String description, double passingScore,
                             Integer durationMinutes, Integer maxAttempts,
                             FeedbackPolicy feedbackPolicy) {
    }

    record SubmitAnswerCommand(UUID questionId, List<UUID> selectedOptionIds,
                               String answerText) {
    }

    record ManualScoreCommand(UUID questionId, double score, String feedback) {
    }

    record GradeCommand(List<ManualScoreCommand> scores,
                        Map<UUID, Double> rubricScores, String feedback) {
    }

    record CreateRubricCommand(String title,
                               List<Rubric.RubricCriterion> criteria) {
    }

    record QuestionView(Question question, QuestionVersion currentVersion) {
    }

    record QuizView(Quiz quiz, List<QuizQuestion> questions,
                    List<QuestionView> questionDetails) {
    }

    record AttemptView(Attempt attempt, List<AttemptAnswer> answers,
                       List<QuestionView> questionDetails, List<QuizQuestion> questions) {
    }

    QuestionView createQuestion(UUID actorId, UUID courseId, CreateQuestionCommand command);

    QuestionView updateQuestion(UUID actorId, UUID questionId, UpdateQuestionCommand command);

    List<QuestionView> listQuestions(UUID actorId, UUID courseId);

    QuestionView getQuestion(UUID actorId, UUID questionId);

    QuizView createQuiz(UUID actorId, UUID courseId, CreateQuizCommand command);

    QuizView addQuestionToQuiz(UUID actorId, UUID quizId, UUID questionId, double points);

    QuizView getQuizForCreator(UUID actorId, UUID quizId);

    QuizView publishQuiz(UUID actorId, UUID quizId);

    List<QuizView> listQuizzesForCourse(UUID actorId, UUID courseId);

    Quiz quizSummary(UUID actorId, UUID quizId);

    AttemptView startAttempt(UUID actorId, UUID quizId);

    AttemptView getAttempt(UUID actorId, UUID attemptId);

    AttemptView getAttemptForCreator(UUID actorId, UUID attemptId);

    int countQuizQuestions(UUID actorId, UUID quizId);

    AttemptView submitAttempt(UUID actorId, UUID attemptId,
                              List<SubmitAnswerCommand> answers);

    AttemptView gradeAttempt(UUID actorId, UUID attemptId, GradeCommand command);

    List<Attempt> listAttemptsForQuiz(UUID actorId, UUID quizId);

    Rubric createRubric(UUID actorId, UUID quizId, CreateRubricCommand command);

    List<Rubric> listRubrics(UUID actorId, UUID quizId);

    Grade gradeOf(UUID actorId, UUID attemptId);
}

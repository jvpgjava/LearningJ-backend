package br.org.educacao.education.assessment.application.port.out;

import br.org.educacao.education.assessment.domain.model.Attempt;
import br.org.educacao.education.assessment.domain.model.AttemptAnswer;
import br.org.educacao.education.assessment.domain.model.Grade;
import br.org.educacao.education.assessment.domain.model.Question;
import br.org.educacao.education.assessment.domain.model.QuestionVersion;
import br.org.educacao.education.assessment.domain.model.Quiz;
import br.org.educacao.education.assessment.domain.model.QuizQuestion;
import br.org.educacao.education.assessment.domain.model.Rubric;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssessmentStore {

    void saveQuestion(Question question);

    Optional<Question> findQuestionById(UUID questionId);

    List<Question> listQuestionsByCourse(UUID courseId);

    void updateQuestionVersion(UUID questionId, int currentVersion);

    void saveQuestionVersion(QuestionVersion version);

    Optional<QuestionVersion> findQuestionVersion(UUID versionId);

    Optional<QuestionVersion> findQuestionVersion(UUID questionId, int version);

    void saveQuiz(Quiz quiz);

    Optional<Quiz> findQuizById(UUID quizId);

    List<Quiz> listQuizzesByCourse(UUID courseId);

    void updateQuizStatus(UUID quizId, String status);

    void saveQuizQuestion(QuizQuestion quizQuestion);

    List<QuizQuestion> listQuizQuestions(UUID quizId);

    boolean isQuestionInQuiz(UUID quizId, UUID questionId);

    void saveAttempt(Attempt attempt);

    Optional<Attempt> findAttemptById(UUID attemptId);

    List<Attempt> listAttemptsByQuizAndUser(UUID quizId, UUID userId);

    List<Attempt> listAttemptsByQuiz(UUID quizId);

    int nextAttemptNumber(UUID quizId, UUID userId);

    void updateAttempt(Attempt attempt);

    void saveAttemptAnswer(AttemptAnswer answer);

    List<AttemptAnswer> listAttemptAnswers(UUID attemptId);

    void saveRubric(Rubric rubric);

    List<Rubric> listRubricsByQuiz(UUID quizId);

    Optional<Rubric> findRubricById(UUID rubricId);

    void saveGrade(Grade grade);

    Optional<Grade> findGradeByAttempt(UUID attemptId);

    /** Tentativas aprovadas do aluno nos quizzes do curso (para certificado). */
    List<Attempt> listPassedAttemptsByUserAndCourse(UUID userId, UUID courseId);
}

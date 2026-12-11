package br.org.educacao.education.assessment.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.CreateQuestionCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.CreateQuizCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.GradeCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.ManualScoreCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.SubmitAnswerCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.UpdateQuestionCommand;
import br.org.educacao.education.assessment.application.port.out.AssessmentStore;
import br.org.educacao.education.assessment.domain.model.AnswerOption;
import br.org.educacao.education.assessment.domain.model.Attempt;
import br.org.educacao.education.assessment.domain.model.AttemptStatus;
import br.org.educacao.education.assessment.domain.model.FeedbackPolicy;
import br.org.educacao.education.assessment.domain.model.Question;
import br.org.educacao.education.assessment.domain.model.QuestionType;
import br.org.educacao.education.assessment.domain.model.QuestionVersion;
import br.org.educacao.education.assessment.domain.model.Quiz;
import br.org.educacao.education.assessment.domain.model.QuizQuestion;
import br.org.educacao.education.assessment.domain.model.QuizStatus;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AssessmentServiceTest {

    @Mock
    AssessmentStore store;

    @Mock
    CatalogStore catalog;

    @Mock
    LearningStore learning;

    @Mock
    CourseAccess access;

    private final UUID actor = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();
    private final UUID quizId = UUID.randomUUID();

    private AssessmentService service() {
        return new AssessmentService(store, catalog, learning, access);
    }

    private Course publishedCourse() {
        return new Course(courseId, "java-basico", "Java", CourseStatus.PUBLISHED);
    }

    private Question question(UUID id) {
        return new Question(id, courseId, "Q1", QuestionType.SINGLE_CHOICE, 1, actor,
                Instant.now());
    }

    private QuestionVersion version(UUID questionId, UUID versionId, UUID correct) {
        return new QuestionVersion(versionId, questionId, 1, "Quanto é 1+1?",
                List.of(new AnswerOption(correct, "2", true, 0),
                        new AnswerOption(UUID.randomUUID(), "3", false, 1)),
                Instant.now());
    }

    private Quiz quiz() {
        return new Quiz(quizId, courseId, "Quiz 1", null, 60.0, 30, 2,
                FeedbackPolicy.SCORE_ONLY, QuizStatus.PUBLISHED, actor, Instant.now());
    }

    @Test
    void criarQuestaoInvalidaRejeita() {
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        assertThrows(IllegalArgumentException.class, () -> service().createQuestion(actor,
                courseId, new CreateQuestionCommand("Q", "enunciado",
                        QuestionType.SINGLE_CHOICE,
                        List.of(new AnswerOption(null, "a", true, 0),
                                new AnswerOption(null, "b", true, 1)))));
        verify(store, never()).saveQuestion(any());
    }

    @Test
    void atualizarQuestaoCriaNovaVersao() {
        UUID questionId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        Question existing = question(questionId);
        when(store.findQuestionById(questionId)).thenReturn(Optional.of(existing));
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        when(store.findQuestionVersion(questionId, 1))
                .thenReturn(Optional.of(version(versionId, versionId, UUID.randomUUID())));
        when(store.findQuestionVersion(any(UUID.class)))
                .thenReturn(Optional.of(new QuestionVersion(UUID.randomUUID(), questionId, 2,
                        "Novo enunciado", List.of(), Instant.now())));
        var created = service().updateQuestion(actor, questionId,
                new UpdateQuestionCommand(null, "Novo enunciado", null));
        assertEquals(2, created.question().currentVersion());
        ArgumentCaptor<QuestionVersion> captor =
                ArgumentCaptor.forClass(QuestionVersion.class);
        verify(store).saveQuestionVersion(captor.capture());
        assertEquals(2, captor.getValue().version());
        assertEquals("Novo enunciado", captor.getValue().statement());
    }

    @Test
    void iniciarTentativaExigeMatriculaEPublicacao() {
        Quiz draft = new Quiz(quizId, courseId, "Quiz", null, 60.0, null, null,
                FeedbackPolicy.SCORE_ONLY, QuizStatus.DRAFT, actor, Instant.now());
        when(store.findQuizById(quizId)).thenReturn(Optional.of(draft));
        assertThrows(ConflictException.class, () -> service().startAttempt(actor, quizId));
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz()));
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.empty());
        assertThrows(ForbiddenException.class, () -> service().startAttempt(actor, quizId));
    }

    @Test
    void iniciarTentativaRespeitaLimite() {
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz()));
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(
                new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE, Instant.now(),
                        null)));
        var old = new Attempt(UUID.randomUUID(), quizId, actor, 1, AttemptStatus.GRADED,
                List.of(), Map.of(), Instant.now(), Instant.now(), 100.0, true, false);
        var old2 = new Attempt(UUID.randomUUID(), quizId, actor, 2, AttemptStatus.GRADED,
                List.of(), Map.of(), Instant.now(), Instant.now(), 100.0, true, false);
        when(store.listAttemptsByQuizAndUser(quizId, actor)).thenReturn(List.of(old, old2));
        assertThrows(ConflictException.class, () -> service().startAttempt(actor, quizId));
    }

    @Test
    void envioCorrigeAutomaticoEReenvioEIdempotente() {
        UUID questionId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        UUID correct = UUID.randomUUID();
        QuestionVersion qv = version(questionId, versionId, correct);
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz()));
        when(store.listQuizQuestions(quizId))
                .thenReturn(List.of(new QuizQuestion(quizId, questionId, versionId, 0, 1.0)));
        when(store.findQuestionVersion(versionId)).thenReturn(Optional.of(qv));
        when(store.findQuestionById(questionId)).thenReturn(Optional.of(question(questionId)));
        Attempt attempt = new Attempt(UUID.randomUUID(), quizId, actor, 1,
                AttemptStatus.IN_PROGRESS, List.of(questionId), Map.of(), Instant.now(), null,
                null, null, false);
        when(store.findAttemptById(attempt.id())).thenReturn(Optional.of(attempt));
        var view = service().submitAttempt(actor, attempt.id(),
                List.of(new SubmitAnswerCommand(questionId, List.of(correct), null)));
        assertEquals(AttemptStatus.GRADED, view.attempt().status());
        assertEquals(100.0, view.attempt().score());
        assertTrue(view.attempt().passed());

        Attempt submitted = new Attempt(attempt.id(), quizId, actor, 1, AttemptStatus.GRADED,
                List.of(questionId), Map.of(), Instant.now(), Instant.now(), 100.0, true,
                false);
        when(store.findAttemptById(attempt.id())).thenReturn(Optional.of(submitted));
        when(store.listAttemptAnswers(attempt.id())).thenReturn(List.of());
        var again = service().submitAttempt(actor, attempt.id(),
                List.of(new SubmitAnswerCommand(questionId, List.of(correct), null)));
        assertEquals(100.0, again.attempt().score());
        verify(store, times(1)).saveAttemptAnswer(any());
    }

    @Test
    void correcaoManualDeDiscursivaFinalizaNota() {
        UUID questionId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        Question essay = new Question(questionId, courseId, "Dissertar",
                QuestionType.ESSAY, 1, actor, Instant.now());
        QuestionVersion qv = new QuestionVersion(versionId, questionId, 1, "Disserte.",
                List.of(), Instant.now());
        when(store.findAttemptById(any())).thenAnswer(inv -> {
            Attempt attempt = new Attempt(UUID.randomUUID(), quizId, actor, 1,
                    AttemptStatus.SUBMITTED, List.of(questionId), Map.of(), Instant.now(),
                    Instant.now(), null, null, false);
            return Optional.of(attempt);
        });
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz()));
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        when(store.listQuizQuestions(quizId))
                .thenReturn(List.of(new QuizQuestion(quizId, questionId, versionId, 0, 1.0)));
        when(store.findQuestionVersion(versionId)).thenReturn(Optional.of(qv));
        when(store.findQuestionById(questionId)).thenReturn(Optional.of(essay));
        when(store.listAttemptAnswers(any())).thenAnswer(inv -> List.of(
                new br.org.educacao.education.assessment.domain.model.AttemptAnswer(
                        UUID.randomUUID(), questionId, versionId, List.of(), "texto", null,
                        null, null)));
        var graded = service().gradeAttempt(actor, UUID.randomUUID(),
                new GradeCommand(List.of(new ManualScoreCommand(questionId, 0.8, "bom")),
                        Map.of(), "parabéns"));
        assertEquals(AttemptStatus.GRADED, graded.attempt().status());
        assertEquals(80.0, graded.attempt().score());
    }

    @Test
    void publicarQuizSemQuestoesDaConflito() {
        when(store.findQuizById(quizId)).thenReturn(Optional.of(
                new Quiz(quizId, courseId, "Quiz", null, 60.0, null, null,
                        FeedbackPolicy.SCORE_ONLY, QuizStatus.DRAFT, actor, Instant.now())));
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        when(store.listQuizQuestions(quizId)).thenReturn(List.of());
        assertThrows(ConflictException.class, () -> service().publishQuiz(actor, quizId));
    }

    @Test
    void criarQuizSemTituloRejeita() {
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        assertThrows(IllegalArgumentException.class,
                () -> service().createQuiz(actor, courseId,
                        new CreateQuizCommand("", null, 60.0, null, null, null)));
    }
}

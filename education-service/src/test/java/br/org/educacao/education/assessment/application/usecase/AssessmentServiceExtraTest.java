package br.org.educacao.education.assessment.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.CreateQuestionCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.CreateQuizCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.CreateRubricCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.GradeCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.SubmitAnswerCommand;
import br.org.educacao.education.assessment.application.port.out.AssessmentStore;
import br.org.educacao.education.assessment.domain.model.AnswerOption;
import br.org.educacao.education.assessment.domain.model.Attempt;
import br.org.educacao.education.assessment.domain.model.AttemptStatus;
import br.org.educacao.education.assessment.domain.model.FeedbackPolicy;
import br.org.educacao.education.assessment.domain.model.Grade;
import br.org.educacao.education.assessment.domain.model.Question;
import br.org.educacao.education.assessment.domain.model.QuestionType;
import br.org.educacao.education.assessment.domain.model.QuestionVersion;
import br.org.educacao.education.assessment.domain.model.Quiz;
import br.org.educacao.education.assessment.domain.model.QuizQuestion;
import br.org.educacao.education.assessment.domain.model.QuizStatus;
import br.org.educacao.education.assessment.domain.model.Rubric;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.learning.domain.model.Enrollment;
import br.org.educacao.education.learning.domain.model.EnrollmentStatus;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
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
class AssessmentServiceExtraTest {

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
    private final UUID questionId = UUID.randomUUID();
    private final UUID versionId = UUID.randomUUID();
    private final UUID correct = UUID.randomUUID();

    private AssessmentService service() {
        return new AssessmentService(store, catalog, learning, access);
    }

    private Course publishedCourse() {
        return new Course(courseId, "java-basico", "Java", CourseStatus.PUBLISHED);
    }

    private Question question() {
        return new Question(questionId, courseId, "Q1", QuestionType.SINGLE_CHOICE, 1,
                actor, Instant.now());
    }

    private QuestionVersion version() {
        return new QuestionVersion(versionId, questionId, 1, "Quanto é 1+1?",
                List.of(new AnswerOption(correct, "2", true, 0),
                        new AnswerOption(UUID.randomUUID(), "3", false, 1)),
                Instant.now());
    }

    private Quiz quiz(QuizStatus status) {
        return new Quiz(quizId, courseId, "Quiz 1", "desc", 60.0, 30, 2,
                FeedbackPolicy.SCORE_ONLY, status, actor, Instant.now());
    }

    private QuizQuestion quizQuestion() {
        return new QuizQuestion(quizId, questionId, versionId, 0, 1.0);
    }

    private void publishedQuizWithQuestion() {
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz(QuizStatus.PUBLISHED)));
        when(store.listQuizQuestions(quizId)).thenReturn(List.of(quizQuestion()));
        when(store.findQuestionVersion(versionId)).thenReturn(Optional.of(version()));
        when(store.findQuestionById(questionId)).thenReturn(Optional.of(question()));
    }

    @Test
    void criarQuestaoSalvaVersaoUm() {
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        when(store.findQuestionVersion(any(UUID.class)))
                .thenReturn(Optional.of(version()));
        var created = service().createQuestion(actor, courseId,
                new CreateQuestionCommand("Q1", "Quanto é 1+1?", QuestionType.SINGLE_CHOICE,
                        List.of(new AnswerOption(null, "2", true, 0),
                                new AnswerOption(null, "3", false, 1))));
        assertEquals(1, created.question().currentVersion());
        assertEquals("Quanto é 1+1?", created.currentVersion().statement());
        verify(store).saveQuestion(any());
        verify(store).saveQuestionVersion(any());
    }

    @Test
    void listarEObterQuestao() {
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        when(store.listQuestionsByCourse(courseId)).thenReturn(List.of(question()));
        when(store.findQuestionVersion(questionId, 1))
                .thenReturn(Optional.of(version()));
        assertEquals(1, service().listQuestions(actor, courseId).size());
        when(store.findQuestionById(questionId)).thenReturn(Optional.of(question()));
        assertEquals(questionId, service().getQuestion(actor, questionId).question().id());
    }

    @Test
    void criarQuizEAdicionarQuestao() {
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz(QuizStatus.DRAFT)));
        when(store.findQuestionById(questionId)).thenReturn(Optional.of(question()));
        when(store.listQuizQuestions(quizId))
                .thenReturn(List.of(), List.of(quizQuestion()));
        when(store.findQuestionVersion(questionId, 1))
                .thenReturn(Optional.of(version()));
        when(store.findQuestionVersion(versionId)).thenReturn(Optional.of(version()));
        var created = service().createQuiz(actor, courseId,
                new CreateQuizCommand("Quiz 1", null, 60.0, null, null, null));
        assertEquals(QuizStatus.DRAFT, created.quiz().status());
        assertEquals(FeedbackPolicy.SCORE_ONLY, created.quiz().feedbackPolicy());
        var updated = service().addQuestionToQuiz(actor, quizId, questionId, 2.0);
        assertEquals(1, updated.questions().size());
        ArgumentCaptor<QuizQuestion> captor = ArgumentCaptor.forClass(QuizQuestion.class);
        verify(store).saveQuizQuestion(captor.capture());
        assertEquals(2.0, captor.getValue().points());
    }

    @Test
    void adicionarQuestaoDuplicadaOuDeOutroCursoDaConflito() {
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz(QuizStatus.DRAFT)));
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        when(store.findQuestionById(questionId)).thenReturn(Optional.of(question()));
        when(store.isQuestionInQuiz(quizId, questionId)).thenReturn(true);
        assertThrows(ConflictException.class,
                () -> service().addQuestionToQuiz(actor, quizId, questionId, 1.0));
        Question otherCourse = new Question(questionId, UUID.randomUUID(), "Q",
                QuestionType.SINGLE_CHOICE, 1, actor, Instant.now());
        when(store.findQuestionById(questionId)).thenReturn(Optional.of(otherCourse));
        assertThrows(ConflictException.class,
                () -> service().addQuestionToQuiz(actor, quizId, questionId, 1.0));
    }

    @Test
    void adicionarQuestaoEmQuizPublicadoDaConflito() {
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz(QuizStatus.PUBLISHED)));
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        assertThrows(ConflictException.class,
                () -> service().addQuestionToQuiz(actor, quizId, questionId, 1.0));
    }

    @Test
    void publicarQuizComQuestoes() {
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz(QuizStatus.DRAFT)));
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        when(store.listQuizQuestions(quizId)).thenReturn(List.of(quizQuestion()));
        when(store.findQuestionById(questionId)).thenReturn(Optional.of(question()));
        when(store.findQuestionVersion(versionId)).thenReturn(Optional.of(version()));
        var published = service().publishQuiz(actor, quizId);
        assertEquals(QuizStatus.PUBLISHED, published.quiz().status());
        verify(store).updateQuizStatus(quizId, "PUBLISHED");
    }

    @Test
    void resumoDeQuizRascunhoExigeEdicao() {
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz(QuizStatus.DRAFT)));
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        doThrow(new ForbiddenException("sem permissão")).when(access)
                .requireEdit(any(), any());
        assertThrows(ForbiddenException.class, () -> service().quizSummary(actor, quizId));
    }

    @Test
    void iniciarTentativaGeraOrdemDeterministica() {
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz(QuizStatus.PUBLISHED)));
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(
                new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE, Instant.now(),
                        null)));
        when(store.listAttemptsByQuizAndUser(quizId, actor)).thenReturn(List.of());
        when(store.listQuizQuestions(quizId)).thenReturn(List.of(quizQuestion()));
        when(store.findQuestionVersion(versionId)).thenReturn(Optional.of(version()));
        when(store.findQuestionById(questionId)).thenReturn(Optional.of(question()));
        when(store.nextAttemptNumber(quizId, actor)).thenReturn(1);
        var first = service().startAttempt(actor, quizId);
        var second = service().startAttempt(actor, quizId);
        assertEquals(first.attempt().questionOrder(), second.attempt().questionOrder());
        assertEquals(first.attempt().optionOrder(), second.attempt().optionOrder());
        assertEquals(1, first.attempt().attemptNumber());
        assertNotNull(first.attempt().startedAt());
        ArgumentCaptor<Attempt> captor = ArgumentCaptor.forClass(Attempt.class);
        verify(store, org.mockito.Mockito.times(2)).saveAttempt(captor.capture());
    }

    @Test
    void iniciarTentativaEmAndamentoDaConflito() {
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz(QuizStatus.PUBLISHED)));
        when(learning.findEnrollment(actor, courseId)).thenReturn(Optional.of(
                new Enrollment(actor, courseId, EnrollmentStatus.ACTIVE, Instant.now(),
                        null)));
        Attempt open = new Attempt(UUID.randomUUID(), quizId, actor, 1,
                AttemptStatus.IN_PROGRESS, List.of(), Map.of(), Instant.now(), null, null,
                null, false);
        when(store.listAttemptsByQuizAndUser(quizId, actor)).thenReturn(List.of(open));
        assertThrows(ConflictException.class, () -> service().startAttempt(actor, quizId));
    }

    @Test
    void envioDeDiscursivaFicaAguardandoCorrecaoManual() {
        UUID essayId = UUID.randomUUID();
        UUID essayVersionId = UUID.randomUUID();
        Question essay = new Question(essayId, courseId, "Dissertar", QuestionType.ESSAY, 1,
                actor, Instant.now());
        QuestionVersion essayVersion = new QuestionVersion(essayVersionId, essayId, 1,
                "Disserte.", List.of(), Instant.now());
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz(QuizStatus.PUBLISHED)));
        when(store.listQuizQuestions(quizId)).thenReturn(
                List.of(new QuizQuestion(quizId, essayId, essayVersionId, 0, 1.0)));
        when(store.findQuestionVersion(essayVersionId)).thenReturn(Optional.of(essayVersion));
        when(store.findQuestionById(essayId)).thenReturn(Optional.of(essay));
        Attempt attempt = new Attempt(UUID.randomUUID(), quizId, actor, 1,
                AttemptStatus.IN_PROGRESS, List.of(essayId), Map.of(), Instant.now(), null,
                null, null, false);
        when(store.findAttemptById(attempt.id())).thenReturn(Optional.of(attempt));
        var view = service().submitAttempt(actor, attempt.id(),
                List.of(new SubmitAnswerCommand(essayId, List.of(), "minha resposta")));
        assertEquals(AttemptStatus.SUBMITTED, view.attempt().status());
        assertEquals(null, view.attempt().score());
        assertTrue(view.attempt().manualPending(view.answers()));
    }

    @Test
    void envioAposPrazoMarcaLate() {
        publishedQuizWithQuestion();
        Attempt attempt = new Attempt(UUID.randomUUID(), quizId, actor, 1,
                AttemptStatus.IN_PROGRESS, List.of(questionId), Map.of(),
                Instant.now().minusSeconds(3600), null, null, null, false);
        when(store.findAttemptById(attempt.id())).thenReturn(Optional.of(attempt));
        var view = service().submitAttempt(actor, attempt.id(),
                List.of(new SubmitAnswerCommand(questionId, List.of(correct), null)));
        assertTrue(view.attempt().late());
        assertEquals(AttemptStatus.GRADED, view.attempt().status());
    }

    @Test
    void envioComQuestaoForaDaTentativaDaNotFound() {
        publishedQuizWithQuestion();
        Attempt attempt = new Attempt(UUID.randomUUID(), quizId, actor, 1,
                AttemptStatus.IN_PROGRESS, List.of(questionId), Map.of(), Instant.now(),
                null, null, null, false);
        when(store.findAttemptById(attempt.id())).thenReturn(Optional.of(attempt));
        assertThrows(NotFoundException.class,
                () -> service().submitAttempt(actor, attempt.id(),
                        List.of(new SubmitAnswerCommand(UUID.randomUUID(), List.of(), null))));
    }

    @Test
    void obterTentativaDeOutroAlunoDaNotFound() {
        Attempt attempt = new Attempt(UUID.randomUUID(), quizId, UUID.randomUUID(), 1,
                AttemptStatus.IN_PROGRESS, List.of(), Map.of(), Instant.now(), null, null,
                null, false);
        when(store.findAttemptById(attempt.id())).thenReturn(Optional.of(attempt));
        assertThrows(NotFoundException.class, () -> service().getAttempt(actor, attempt.id()));
    }

    @Test
    void correcaoManualAntesDoEnvioDaConflito() {
        Attempt attempt = new Attempt(UUID.randomUUID(), quizId, actor, 1,
                AttemptStatus.IN_PROGRESS, List.of(questionId), Map.of(), Instant.now(),
                null, null, null, false);
        when(store.findAttemptById(attempt.id())).thenReturn(Optional.of(attempt));
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz(QuizStatus.PUBLISHED)));
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        assertThrows(ConflictException.class,
                () -> service().gradeAttempt(actor, attempt.id(),
                        new GradeCommand(List.of(), Map.of(), null)));
    }

    @Test
    void rubricasECorrecaoRegistrada() {
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz(QuizStatus.PUBLISHED)));
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        var rubric = service().createRubric(actor, quizId,
                new CreateRubricCommand("Clareza",
                        List.of(new Rubric.RubricCriterion(null, "Estrutura", 2.0, null))));
        assertEquals("Clareza", rubric.title());
        assertEquals(1, rubric.criteria().size());
        verify(store).saveRubric(any());
        when(store.listRubricsByQuiz(quizId)).thenReturn(List.of(rubric));
        assertEquals(1, service().listRubrics(actor, quizId).size());
        Attempt attempt = new Attempt(UUID.randomUUID(), quizId, actor, 1,
                AttemptStatus.GRADED, List.of(questionId), Map.of(), Instant.now(),
                Instant.now(), 100.0, true, false);
        when(store.findAttemptById(attempt.id())).thenReturn(Optional.of(attempt));
        when(store.findGradeByAttempt(attempt.id())).thenReturn(Optional.of(
                new Grade(attempt.id(), actor, 100.0, true, "ótimo", Map.of(),
                        Instant.now())));
        assertEquals(100.0, service().gradeOf(actor, attempt.id()).score());
        when(store.listAttemptsByQuiz(quizId)).thenReturn(List.of(attempt));
        assertEquals(1, service().listAttemptsForQuiz(actor, quizId).size());
        when(store.findAttemptById(attempt.id())).thenReturn(Optional.of(attempt));
        when(store.listQuizQuestions(quizId)).thenReturn(List.of(quizQuestion()));
        when(store.findQuestionVersion(versionId)).thenReturn(Optional.of(version()));
        when(store.findQuestionById(questionId)).thenReturn(Optional.of(question()));
        var detail = service().getAttemptForCreator(actor, attempt.id());
        assertEquals(attempt.id(), detail.attempt().id());
    }

    @Test
    void correcaoRegistradaDeOutroAlunoExigeEdicao() {
        UUID other = UUID.randomUUID();
        Attempt attempt = new Attempt(UUID.randomUUID(), quizId, other, 1,
                AttemptStatus.GRADED, List.of(questionId), Map.of(), Instant.now(),
                Instant.now(), 100.0, true, false);
        when(store.findAttemptById(attempt.id())).thenReturn(Optional.of(attempt));
        when(store.findQuizById(quizId)).thenReturn(Optional.of(quiz(QuizStatus.PUBLISHED)));
        when(access.requireCourse(courseId)).thenReturn(publishedCourse());
        doThrow(new ForbiddenException("sem permissão")).when(access)
                .requireEdit(any(), any());
        assertThrows(ForbiddenException.class, () -> service().gradeOf(actor, attempt.id()));
    }
}

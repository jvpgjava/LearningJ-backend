package br.org.educacao.education.assessment.application.usecase;

import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase;
import br.org.educacao.education.assessment.application.port.out.AssessmentStore;
import br.org.educacao.education.assessment.domain.model.AnswerOption;
import br.org.educacao.education.assessment.domain.model.Attempt;
import br.org.educacao.education.assessment.domain.model.AttemptAnswer;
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
import br.org.educacao.education.assessment.domain.service.AttemptGrader;
import br.org.educacao.education.assessment.domain.service.QuizRandomizer;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.learning.application.port.out.LearningStore;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssessmentService implements AssessmentUseCase {

    private final AssessmentStore store;
    private final CatalogStore catalog;
    private final LearningStore learning;
    private final CourseAccess access;

    public AssessmentService(AssessmentStore store, CatalogStore catalog,
                             LearningStore learning, CourseAccess access) {
        this.store = store;
        this.catalog = catalog;
        this.learning = learning;
        this.access = access;
    }

    @Override
    @Transactional
    public QuestionView createQuestion(UUID actorId, UUID courseId,
                                       CreateQuestionCommand command) {
        Course course = access.requireCourse(courseId);
        access.requireEdit(actorId, course);
        QuestionVersion.validateOptions(command.type(), command.options());
        Instant now = Instant.now();
        UUID questionId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        List<AnswerOption> options = withIds(command.options());
        Question question = new Question(questionId, courseId, command.title(),
                command.type(), 1, actorId, now);
        store.saveQuestion(question);
        store.saveQuestionVersion(new QuestionVersion(versionId, questionId, 1,
                command.statement(), options, now));
        return new QuestionView(question, store.findQuestionVersion(versionId).orElseThrow());
    }

    @Override
    @Transactional
    public QuestionView updateQuestion(UUID actorId, UUID questionId,
                                       UpdateQuestionCommand command) {
        Question question = store.findQuestionById(questionId)
                .orElseThrow(() -> new NotFoundException("questão não encontrada"));
        access.requireEdit(actorId, access.requireCourse(question.courseId()));
        QuestionVersion current = store.findQuestionVersion(questionId, question.currentVersion())
                .orElseThrow(() -> new NotFoundException("versão da questão não encontrada"));
        String statement = command.statement() == null ? current.statement()
                : command.statement();
        List<AnswerOption> options = command.options() == null ? current.options()
                : withIds(command.options());
        QuestionVersion.validateOptions(question.type(), options);
        int nextVersion = question.currentVersion() + 1;
        Instant now = Instant.now();
        UUID versionId = UUID.randomUUID();
        store.saveQuestionVersion(new QuestionVersion(versionId, questionId, nextVersion,
                statement, options, now));
        store.updateQuestionVersion(questionId, nextVersion);
        Question updated = new Question(question.id(), question.courseId(),
                command.title() == null ? question.title() : command.title(),
                question.type(), nextVersion, question.createdBy(), question.createdAt());
        return new QuestionView(updated,
                store.findQuestionVersion(versionId).orElseThrow());
    }

    @Override
    public List<QuestionView> listQuestions(UUID actorId, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requireEdit(actorId, course);
        return store.listQuestionsByCourse(courseId).stream()
                .map(q -> new QuestionView(q, currentVersionOf(q))).toList();
    }

    @Override
    public QuestionView getQuestion(UUID actorId, UUID questionId) {
        Question question = store.findQuestionById(questionId)
                .orElseThrow(() -> new NotFoundException("questão não encontrada"));
        access.requireEdit(actorId, access.requireCourse(question.courseId()));
        return new QuestionView(question, currentVersionOf(question));
    }

    @Override
    @Transactional
    public QuizView createQuiz(UUID actorId, UUID courseId, CreateQuizCommand command) {
        Course course = access.requireCourse(courseId);
        access.requireEdit(actorId, course);
        Quiz quiz = new Quiz(UUID.randomUUID(), courseId, command.title(),
                command.description(), command.passingScore(), command.durationMinutes(),
                command.maxAttempts(),
                command.feedbackPolicy() == null ? FeedbackPolicy.SCORE_ONLY
                        : command.feedbackPolicy(),
                QuizStatus.DRAFT, actorId, Instant.now());
        store.saveQuiz(quiz);
        return new QuizView(quiz, List.of(), List.of());
    }

    @Override
    @Transactional
    public QuizView addQuestionToQuiz(UUID actorId, UUID quizId, UUID questionId,
                                      double points) {
        Quiz quiz = requireQuizForEdit(actorId, quizId);
        if (quiz.status() == QuizStatus.PUBLISHED) {
            throw new ConflictException("quiz publicado não aceita novas questões");
        }
        Question question = store.findQuestionById(questionId)
                .orElseThrow(() -> new NotFoundException("questão não encontrada"));
        if (!question.courseId().equals(quiz.courseId())) {
            throw new ConflictException("questão de outro curso");
        }
        if (store.isQuestionInQuiz(quizId, questionId)) {
            throw new ConflictException("questão já está no quiz");
        }
        int position = store.listQuizQuestions(quizId).size();
        QuestionVersion version = currentVersionOf(question);
        store.saveQuizQuestion(new QuizQuestion(quizId, questionId, version.id(), position,
                points));
        return quizView(quiz);
    }

    @Override
    public QuizView getQuizForCreator(UUID actorId, UUID quizId) {
        return quizView(requireQuizForEdit(actorId, quizId));
    }

    @Override
    @Transactional
    public QuizView publishQuiz(UUID actorId, UUID quizId) {
        Quiz quiz = requireQuizForEdit(actorId, quizId);
        if (store.listQuizQuestions(quizId).isEmpty()) {
            throw new ConflictException("quiz sem questões não pode ser publicado");
        }
        store.updateQuizStatus(quizId, QuizStatus.PUBLISHED.name());
        Quiz published = new Quiz(quiz.id(), quiz.courseId(), quiz.title(),
                quiz.description(), quiz.passingScore(), quiz.durationMinutes(),
                quiz.maxAttempts(), quiz.feedbackPolicy(), QuizStatus.PUBLISHED,
                quiz.createdBy(), quiz.createdAt());
        return quizView(published);
    }

    @Override
    public List<QuizView> listQuizzesForCourse(UUID actorId, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requireEdit(actorId, course);
        return store.listQuizzesByCourse(courseId).stream().map(this::quizView).toList();
    }

    @Override
    public Quiz quizSummary(UUID actorId, UUID quizId) {
        Quiz quiz = store.findQuizById(quizId)
                .orElseThrow(() -> new NotFoundException("quiz não encontrado"));
        Course course = access.requireCourse(quiz.courseId());
        access.requireView(actorId, course);
        if (quiz.status() != QuizStatus.PUBLISHED) {
            access.requireEdit(actorId, course);
        }
        return quiz;
    }

    @Override
    @Transactional
    public AttemptView startAttempt(UUID actorId, UUID quizId) {
        Quiz quiz = store.findQuizById(quizId)
                .orElseThrow(() -> new NotFoundException("quiz não encontrado"));
        if (quiz.status() != QuizStatus.PUBLISHED) {
            throw new ConflictException("quiz não publicado");
        }
        learning.findEnrollment(actorId, quiz.courseId())
                .filter(e -> e.isActive())
                .orElseThrow(() -> new ForbiddenException("matrícula ativa necessária"));
        List<Attempt> previous = store.listAttemptsByQuizAndUser(quizId, actorId);
        if (previous.stream().anyMatch(a -> a.status() == AttemptStatus.IN_PROGRESS)) {
            throw new ConflictException("há uma tentativa em andamento");
        }
        if (quiz.maxAttempts() != null && previous.size() >= quiz.maxAttempts()) {
            throw new ConflictException("limite de tentativas atingido");
        }
        List<QuizQuestion> questions = store.listQuizQuestions(quizId);
        List<QuestionVersion> versions = questions.stream()
                .map(q -> store.findQuestionVersion(q.questionVersionId())
                        .orElseThrow(() -> new NotFoundException("versão da questão ausente")))
                .toList();
        int attemptNumber = store.nextAttemptNumber(quizId, actorId);
        long seed = QuizRandomizer.seed(quizId, actorId, attemptNumber);
        List<UUID> questionOrder = QuizRandomizer.shuffleQuestions(
                questions.stream().map(QuizQuestion::questionId).toList(), seed);
        Map<UUID, List<UUID>> optionOrder = QuizRandomizer.shuffleOptions(versions, seed);
        Attempt attempt = new Attempt(UUID.randomUUID(), quizId, actorId, attemptNumber,
                AttemptStatus.IN_PROGRESS, questionOrder, optionOrder, Instant.now(), null,
                null, null, false);
        store.saveAttempt(attempt);
        return attemptView(attempt, List.of(), versions);
    }

    @Override
    public AttemptView getAttempt(UUID actorId, UUID attemptId) {
        Attempt attempt = requireOwnAttempt(actorId, attemptId);
        return attemptView(attempt, store.listAttemptAnswers(attemptId),
                versionsOf(attempt));
    }

    @Override
    public AttemptView getAttemptForCreator(UUID actorId, UUID attemptId) {
        Attempt attempt = store.findAttemptById(attemptId)
                .orElseThrow(() -> new NotFoundException("tentativa não encontrada"));
        Quiz quiz = store.findQuizById(attempt.quizId())
                .orElseThrow(() -> new NotFoundException("quiz não encontrado"));
        access.requireEdit(actorId, access.requireCourse(quiz.courseId()));
        return attemptView(attempt, store.listAttemptAnswers(attemptId),
                versionsOf(attempt));
    }

    @Override
    public int countQuizQuestions(UUID actorId, UUID quizId) {
        quizSummary(actorId, quizId);
        return store.listQuizQuestions(quizId).size();
    }

    @Override
    @Transactional
    public AttemptView submitAttempt(UUID actorId, UUID attemptId,
                                     List<SubmitAnswerCommand> answers) {
        Attempt attempt = requireOwnAttempt(actorId, attemptId);
        if (attempt.isSubmitted()) {
            return attemptView(attempt, store.listAttemptAnswers(attemptId),
                    versionsOf(attempt));
        }
        Quiz quiz = store.findQuizById(attempt.quizId())
                .orElseThrow(() -> new NotFoundException("quiz não encontrado"));
        List<QuizQuestion> questions = store.listQuizQuestions(attempt.quizId());
        List<QuestionVersion> versions = versionsOf(attempt);
        Map<UUID, QuestionVersion> byQuestion = new HashMap<>();
        Map<UUID, Question> questionById = new HashMap<>();
        for (QuestionVersion version : versions) {
            byQuestion.put(version.questionId(), version);
            store.findQuestionById(version.questionId()).ifPresent(q -> questionById.put(q.id(), q));
        }
        Instant now = Instant.now();
        boolean late = quiz.durationMinutes() != null
                && now.isAfter(attempt.startedAt().plus(Duration.ofMinutes(quiz.durationMinutes())));
        List<AttemptAnswer> saved = new ArrayList<>();
        for (SubmitAnswerCommand command : answers == null ? List.<SubmitAnswerCommand>of() : answers) {
            QuestionVersion version = byQuestion.get(command.questionId());
            if (version == null) {
                throw new NotFoundException("questão não pertence a esta tentativa");
            }
            Question question = questionById.get(command.questionId());
            if (question == null) {
                throw new NotFoundException("questão não encontrada");
            }
            AttemptAnswer draft = new AttemptAnswer(attempt.id(), command.questionId(),
                    version.id(), command.selectedOptionIds(), command.answerText(),
                    null, null, null);
            Double auto = AttemptGrader.autoScore(question.type(), version, draft);
            AttemptAnswer scored = new AttemptAnswer(attempt.id(), command.questionId(),
                    version.id(), command.selectedOptionIds(), command.answerText(),
                    auto, null, null);
            store.saveAttemptAnswer(scored);
            saved.add(scored);
        }
        for (QuizQuestion question : questions) {
            if (saved.stream().noneMatch(a -> a.questionId().equals(question.questionId()))) {
                QuestionVersion version = byQuestion.get(question.questionId());
                Question q = questionById.get(question.questionId());
                Double auto = AttemptGrader.autoScore(q.type(), version,
                        new AttemptAnswer(attempt.id(), question.questionId(), version.id(),
                                List.of(), null, null, null, null));
                AttemptAnswer blank = new AttemptAnswer(attempt.id(), question.questionId(),
                        version.id(), List.of(), null, auto, null, null);
                store.saveAttemptAnswer(blank);
                saved.add(blank);
            }
        }
        Double total = AttemptGrader.totalScore(questions, saved);
        AttemptStatus status = total == null ? AttemptStatus.SUBMITTED : AttemptStatus.GRADED;
        Boolean passed = total == null ? null : total >= quiz.passingScore();
        Attempt updated = new Attempt(attempt.id(), attempt.quizId(), attempt.userId(),
                attempt.attemptNumber(), status, attempt.questionOrder(),
                attempt.optionOrder(), attempt.startedAt(), now, total, passed, late);
        store.updateAttempt(updated);
        if (status == AttemptStatus.GRADED) {
            store.saveGrade(new Grade(attempt.id(), actorId, total, passed, null, Map.of(), now));
        }
        return attemptView(updated, saved, versions);
    }

    @Override
    @Transactional
    public AttemptView gradeAttempt(UUID actorId, UUID attemptId, GradeCommand command) {
        Attempt attempt = store.findAttemptById(attemptId)
                .orElseThrow(() -> new NotFoundException("tentativa não encontrada"));
        Quiz quiz = store.findQuizById(attempt.quizId())
                .orElseThrow(() -> new NotFoundException("quiz não encontrado"));
        access.requireEdit(actorId, access.requireCourse(quiz.courseId()));
        if (attempt.status() == AttemptStatus.IN_PROGRESS) {
            throw new ConflictException("tentativa ainda em andamento");
        }
        List<QuizQuestion> questions = store.listQuizQuestions(attempt.quizId());
        List<AttemptAnswer> current = store.listAttemptAnswers(attemptId);
        Map<UUID, AttemptAnswer> byQuestion = new HashMap<>();
        current.forEach(a -> byQuestion.put(a.questionId(), a));
        List<AttemptAnswer> graded = new ArrayList<>();
        for (ManualScoreCommand score : command.scores()) {
            AttemptAnswer existing = byQuestion.get(score.questionId());
            if (existing == null) {
                throw new NotFoundException("resposta não encontrada para a questão");
            }
            if (score.score() < 0 || score.score() > 1) {
                throw new IllegalArgumentException("nota manual deve estar entre 0 e 1");
            }
            AttemptAnswer updated = new AttemptAnswer(existing.attemptId(),
                    existing.questionId(), existing.questionVersionId(),
                    existing.selectedOptionIds(), existing.answerText(), existing.autoScore(),
                    score.score(), score.feedback());
            store.saveAttemptAnswer(updated);
            graded.add(updated);
        }
        for (AttemptAnswer answer : current) {
            if (!graded.contains(answer)) {
                graded.add(answer);
            }
        }
        Double total = AttemptGrader.totalScore(questions, graded);
        if (total == null) {
            throw new ConflictException("ainda há questões sem nota");
        }
        boolean passed = total >= quiz.passingScore();
        Instant now = Instant.now();
        Attempt updated = new Attempt(attempt.id(), attempt.quizId(), attempt.userId(),
                attempt.attemptNumber(), AttemptStatus.GRADED, attempt.questionOrder(),
                attempt.optionOrder(), attempt.startedAt(), attempt.submittedAt(), total,
                passed, attempt.late());
        store.updateAttempt(updated);
        store.saveGrade(new Grade(attempt.id(), actorId, total, passed, command.feedback(),
                command.rubricScores() == null ? Map.of() : command.rubricScores(), now));
        return attemptView(updated, graded, versionsOf(updated));
    }

    @Override
    public List<Attempt> listAttemptsForQuiz(UUID actorId, UUID quizId) {
        Quiz quiz = requireQuizForEdit(actorId, quizId);
        return store.listAttemptsByQuiz(quiz.id());
    }

    @Override
    @Transactional
    public Rubric createRubric(UUID actorId, UUID quizId, CreateRubricCommand command) {
        Quiz quiz = requireQuizForEdit(actorId, quizId);
        List<Rubric.RubricCriterion> criteria = command.criteria() == null ? List.of()
                : command.criteria().stream()
                        .map(c -> new Rubric.RubricCriterion(UUID.randomUUID(), c.title(),
                                c.maxScore(), c.description()))
                        .toList();
        Rubric rubric = new Rubric(UUID.randomUUID(), quiz.id(), command.title(), criteria,
                actorId, Instant.now());
        store.saveRubric(rubric);
        return rubric;
    }

    @Override
    public List<Rubric> listRubrics(UUID actorId, UUID quizId) {
        Quiz quiz = requireQuizForEdit(actorId, quizId);
        return store.listRubricsByQuiz(quiz.id());
    }

    @Override
    public Grade gradeOf(UUID actorId, UUID attemptId) {
        Attempt attempt = store.findAttemptById(attemptId)
                .orElseThrow(() -> new NotFoundException("tentativa não encontrada"));
        if (attempt.userId().equals(actorId)) {
            return store.findGradeByAttempt(attemptId)
                    .orElseThrow(() -> new NotFoundException("correção não encontrada"));
        }
        Quiz quiz = store.findQuizById(attempt.quizId())
                .orElseThrow(() -> new NotFoundException("quiz não encontrado"));
        access.requireEdit(actorId, access.requireCourse(quiz.courseId()));
        return store.findGradeByAttempt(attemptId)
                .orElseThrow(() -> new NotFoundException("correção não encontrada"));
    }

    private Quiz requireQuizForEdit(UUID actorId, UUID quizId) {
        Quiz quiz = store.findQuizById(quizId)
                .orElseThrow(() -> new NotFoundException("quiz não encontrado"));
        access.requireEdit(actorId, access.requireCourse(quiz.courseId()));
        return quiz;
    }

    private Attempt requireOwnAttempt(UUID actorId, UUID attemptId) {
        Attempt attempt = store.findAttemptById(attemptId)
                .orElseThrow(() -> new NotFoundException("tentativa não encontrada"));
        if (!attempt.userId().equals(actorId)) {
            throw new NotFoundException("tentativa não encontrada");
        }
        return attempt;
    }

    private QuestionVersion currentVersionOf(Question question) {
        return store.findQuestionVersion(question.id(), question.currentVersion())
                .orElseThrow(() -> new NotFoundException("versão da questão não encontrada"));
    }

    private List<QuestionVersion> versionsOf(Attempt attempt) {
        return store.listQuizQuestions(attempt.quizId()).stream()
                .map(q -> store.findQuestionVersion(q.questionVersionId())
                        .orElseThrow(() -> new NotFoundException("versão da questão ausente")))
                .toList();
    }

    private QuizView quizView(Quiz quiz) {
        List<QuizQuestion> questions = store.listQuizQuestions(quiz.id());
        List<QuestionView> details = questions.stream()
                .map(q -> {
                    Question question = store.findQuestionById(q.questionId()).orElseThrow();
                    return new QuestionView(question, store
                            .findQuestionVersion(q.questionVersionId()).orElseThrow());
                }).toList();
        return new QuizView(quiz, questions, details);
    }

    private AttemptView attemptView(Attempt attempt, List<AttemptAnswer> answers,
                                    List<QuestionVersion> versions) {
        List<QuestionView> details = versions.stream()
                .map(v -> new QuestionView(
                        store.findQuestionById(v.questionId()).orElseThrow(), v))
                .toList();
        return new AttemptView(attempt, answers, details,
                store.listQuizQuestions(attempt.quizId()));
    }

    private static List<AnswerOption> withIds(List<AnswerOption> options) {
        if (options == null) {
            return List.of();
        }
        return options.stream()
                .map(o -> new AnswerOption(o.id() == null ? UUID.randomUUID() : o.id(),
                        o.text(), o.correct(), o.position()))
                .toList();
    }
}

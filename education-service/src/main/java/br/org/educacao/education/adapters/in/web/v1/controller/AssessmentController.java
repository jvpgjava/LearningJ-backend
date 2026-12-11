package br.org.educacao.education.adapters.in.web.v1.controller;

import br.org.educacao.education.adapters.in.web.v1.ActorResolver;
import br.org.educacao.education.adapters.in.web.v1.dto.request.AddQuizQuestionRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.CreateQuestionRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.CreateQuizRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.CreateRubricRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.GradeAttemptRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.SubmitAttemptRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.request.UpdateQuestionRequest;
import br.org.educacao.education.adapters.in.web.v1.dto.response.AssessmentResponses.AttemptResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.AssessmentResponses.GradeResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.AssessmentResponses.QuestionResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.AssessmentResponses.QuizResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.AssessmentResponses.QuizSummaryResponse;
import br.org.educacao.education.adapters.in.web.v1.dto.response.AssessmentResponses.RubricResponse;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.CreateQuestionCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.CreateQuizCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.CreateRubricCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.GradeCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.ManualScoreCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.SubmitAnswerCommand;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.UpdateQuestionCommand;
import br.org.educacao.education.assessment.domain.model.AnswerOption;
import br.org.educacao.education.assessment.domain.model.FeedbackPolicy;
import br.org.educacao.education.assessment.domain.model.QuestionType;
import br.org.educacao.education.assessment.domain.model.Rubric.RubricCriterion;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AssessmentController {

    private final AssessmentUseCase assessment;

    public AssessmentController(AssessmentUseCase assessment) {
        this.assessment = assessment;
    }

    @PostMapping("/creator/courses/{courseId}/questions")
    public ResponseEntity<QuestionResponse> createQuestion(Authentication authentication,
            @PathVariable UUID courseId, @Valid @RequestBody CreateQuestionRequest request) {
        var created = assessment.createQuestion(ActorResolver.currentUserId(authentication),
                courseId, toCommand(request));
        return ResponseEntity
                .created(URI.create("/api/v1/creator/questions/" + created.question().id()))
                .body(QuestionResponse.creatorFrom(created));
    }

    @PatchMapping("/creator/questions/{questionId}")
    public QuestionResponse updateQuestion(Authentication authentication,
            @PathVariable UUID questionId, @Valid @RequestBody UpdateQuestionRequest request) {
        return QuestionResponse.creatorFrom(assessment.updateQuestion(
                ActorResolver.currentUserId(authentication), questionId,
                new UpdateQuestionCommand(request.title(), request.statement(),
                        request.options() == null ? null : toOptions(request.options()))));
    }

    @GetMapping("/creator/courses/{courseId}/questions")
    public List<QuestionResponse> listQuestions(Authentication authentication,
            @PathVariable UUID courseId) {
        return assessment.listQuestions(ActorResolver.currentUserId(authentication), courseId)
                .stream().map(QuestionResponse::creatorFrom).toList();
    }

    @GetMapping("/creator/questions/{questionId}")
    public QuestionResponse getQuestion(Authentication authentication,
            @PathVariable UUID questionId) {
        return QuestionResponse.creatorFrom(
                assessment.getQuestion(ActorResolver.currentUserId(authentication), questionId));
    }

    @PostMapping("/creator/courses/{courseId}/quizzes")
    public ResponseEntity<QuizResponse> createQuiz(Authentication authentication,
            @PathVariable UUID courseId, @Valid @RequestBody CreateQuizRequest request) {
        var created = assessment.createQuiz(ActorResolver.currentUserId(authentication), courseId,
                new CreateQuizCommand(request.title(), request.description(),
                        request.passingScore(), request.durationMinutes(), request.maxAttempts(),
                        request.feedbackPolicy() == null ? null
                                : FeedbackPolicy.valueOf(request.feedbackPolicy())));
        return ResponseEntity
                .created(URI.create("/api/v1/creator/quizzes/" + created.quiz().id()))
                .body(QuizResponse.creatorFrom(created));
    }

    @PostMapping("/creator/quizzes/{quizId}/questions")
    public QuizResponse addQuestionToQuiz(Authentication authentication,
            @PathVariable UUID quizId, @Valid @RequestBody AddQuizQuestionRequest request) {
        return QuizResponse.creatorFrom(assessment.addQuestionToQuiz(
                ActorResolver.currentUserId(authentication), quizId, request.questionId(),
                request.points()));
    }

    @GetMapping("/creator/quizzes/{quizId}")
    public QuizResponse getQuizForCreator(Authentication authentication,
            @PathVariable UUID quizId) {
        return QuizResponse.creatorFrom(
                assessment.getQuizForCreator(ActorResolver.currentUserId(authentication), quizId));
    }

    @GetMapping("/creator/courses/{courseId}/quizzes")
    public List<QuizResponse> listQuizzes(Authentication authentication,
            @PathVariable UUID courseId) {
        return assessment.listQuizzesForCourse(ActorResolver.currentUserId(authentication),
                        courseId).stream().map(QuizResponse::creatorFrom).toList();
    }

    @PostMapping("/creator/quizzes/{quizId}/publish")
    public QuizResponse publishQuiz(Authentication authentication, @PathVariable UUID quizId) {
        return QuizResponse.creatorFrom(
                assessment.publishQuiz(ActorResolver.currentUserId(authentication), quizId));
    }

    @PostMapping("/creator/quizzes/{quizId}/rubrics")
    public ResponseEntity<RubricResponse> createRubric(Authentication authentication,
            @PathVariable UUID quizId, @Valid @RequestBody CreateRubricRequest request) {
        var rubric = assessment.createRubric(ActorResolver.currentUserId(authentication), quizId,
                new CreateRubricCommand(request.title(),
                        request.criteria() == null ? List.of()
                                : request.criteria().stream()
                                        .map(c -> new RubricCriterion(null, c.title(),
                                                c.maxScore(), c.description()))
                                        .toList()));
        return ResponseEntity
                .created(URI.create("/api/v1/creator/quizzes/" + quizId + "/rubrics/"
                        + rubric.id()))
                .body(RubricResponse.from(rubric));
    }

    @GetMapping("/creator/quizzes/{quizId}/rubrics")
    public List<RubricResponse> listRubrics(Authentication authentication,
            @PathVariable UUID quizId) {
        return assessment.listRubrics(ActorResolver.currentUserId(authentication), quizId)
                .stream().map(RubricResponse::from).toList();
    }

    @GetMapping("/creator/quizzes/{quizId}/attempts")
    public List<AttemptResponse> listAttemptsForQuiz(Authentication authentication,
            @PathVariable UUID quizId) {
        UUID actorId = ActorResolver.currentUserId(authentication);
        return assessment.listAttemptsForQuiz(actorId, quizId).stream()
                .map(attempt -> AttemptResponse.creatorFrom(
                        assessment.getAttemptForCreator(actorId, attempt.id())))
                .toList();
    }

    @GetMapping("/creator/attempts/{attemptId}")
    public AttemptResponse getAttemptForCreator(Authentication authentication,
            @PathVariable UUID attemptId) {
        return AttemptResponse.creatorFrom(assessment.getAttemptForCreator(
                ActorResolver.currentUserId(authentication), attemptId));
    }

    @PostMapping("/creator/attempts/{attemptId}/grade")
    public AttemptResponse gradeAttempt(Authentication authentication,
            @PathVariable UUID attemptId, @Valid @RequestBody GradeAttemptRequest request) {
        var graded = assessment.gradeAttempt(ActorResolver.currentUserId(authentication),
                attemptId,
                new GradeCommand(
                        request.scores() == null ? List.of()
                                : request.scores().stream()
                                        .map(s -> new ManualScoreCommand(s.questionId(),
                                                s.score(), s.feedback()))
                                        .toList(),
                        request.rubricScores() == null ? Map.of() : request.rubricScores(),
                        request.feedback()));
        return AttemptResponse.creatorFrom(graded);
    }

    @GetMapping("/creator/attempts/{attemptId}/grade")
    public GradeResponse gradeOf(Authentication authentication,
            @PathVariable UUID attemptId) {
        return GradeResponse.from(
                assessment.gradeOf(ActorResolver.currentUserId(authentication), attemptId));
    }

    @GetMapping("/quizzes/{quizId}")
    public QuizSummaryResponse quizSummary(Authentication authentication,
            @PathVariable UUID quizId) {
        UUID actorId = ActorResolver.currentUserId(authentication);
        var quiz = assessment.quizSummary(actorId, quizId);
        return QuizSummaryResponse.from(quiz, assessment.countQuizQuestions(actorId, quizId));
    }

    @PostMapping("/quizzes/{quizId}/attempts")
    public ResponseEntity<AttemptResponse> startAttempt(Authentication authentication,
            @PathVariable UUID quizId) {
        var attempt = assessment.startAttempt(ActorResolver.currentUserId(authentication), quizId);
        return ResponseEntity
                .created(URI.create("/api/v1/attempts/" + attempt.attempt().id()))
                .body(AttemptResponse.studentFrom(attempt,
                        assessment.quizSummary(ActorResolver.currentUserId(authentication),
                                quizId).feedbackPolicy()));
    }

    @GetMapping("/attempts/{attemptId}")
    public AttemptResponse getAttempt(Authentication authentication,
            @PathVariable UUID attemptId) {
        UUID actorId = ActorResolver.currentUserId(authentication);
        var attempt = assessment.getAttempt(actorId, attemptId);
        var quiz = assessment.quizSummary(actorId, attempt.attempt().quizId());
        return AttemptResponse.studentFrom(attempt, quiz.feedbackPolicy());
    }

    @PostMapping("/attempts/{attemptId}/submit")
    public AttemptResponse submitAttempt(Authentication authentication,
            @PathVariable UUID attemptId, @Valid @RequestBody SubmitAttemptRequest request) {
        UUID actorId = ActorResolver.currentUserId(authentication);
        var attempt = assessment.submitAttempt(actorId, attemptId,
                request.answers() == null ? List.of()
                        : request.answers().stream()
                                .map(a -> new SubmitAnswerCommand(a.questionId(),
                                        a.selectedOptionIds() == null ? List.of()
                                                : a.selectedOptionIds(),
                                        a.answerText()))
                                .toList());
        var quiz = assessment.quizSummary(actorId, attempt.attempt().quizId());
        return AttemptResponse.studentFrom(attempt, quiz.feedbackPolicy());
    }

    private static CreateQuestionCommand toCommand(CreateQuestionRequest request) {
        return new CreateQuestionCommand(request.title(), request.statement(),
                QuestionType.valueOf(request.type()),
                request.options() == null ? List.of() : toOptions(request.options()));
    }

    private static List<AnswerOption> toOptions(
            List<CreateQuestionRequest.OptionRequest> options) {
        return options.stream()
                .map(o -> new AnswerOption(null, o.text(), o.correct(), o.position()))
                .toList();
    }
}

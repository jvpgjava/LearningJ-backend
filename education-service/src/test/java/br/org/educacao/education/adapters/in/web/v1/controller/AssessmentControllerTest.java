package br.org.educacao.education.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.AttemptView;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.QuestionView;
import br.org.educacao.education.assessment.application.port.in.AssessmentUseCase.QuizView;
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
import br.org.educacao.education.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.education.shared.infrastructure.web.GlobalExceptionHandler;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = AssessmentController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class AssessmentControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    AssessmentUseCase assessment;

    @TestConfiguration
    static class MockJwtDecoderConfig {

        @Bean
        @Primary
        JwtDecoder mockJwtDecoder() {
            return Mockito.mock(JwtDecoder.class);
        }
    }

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID COURSE_ID = UUID.randomUUID();
    private static final UUID QUIZ_ID = UUID.randomUUID();

    private Quiz quiz() {
        return new Quiz(QUIZ_ID, COURSE_ID, "Quiz 1", null, 60.0, 30, 2,
                FeedbackPolicy.FULL, QuizStatus.PUBLISHED, ACTOR, Instant.now());
    }

    @Test
    void criarQuestaoSemTituloRetorna400() throws Exception {
        mockMvc.perform(post("/api/v1/creator/courses/" + COURSE_ID + "/questions")
                        .with(jwt().jwt(j -> j.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"","statement":"x","type":"SINGLE_CHOICE",
                                 "options":[{"text":"a","correct":true,"position":0}]}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void resumoDoQuizNaoVazaGabarito() throws Exception {
        when(assessment.quizSummary(any(), any())).thenReturn(quiz());
        when(assessment.countQuizQuestions(any(), any())).thenReturn(3);
        mockMvc.perform(get("/api/v1/quizzes/" + QUIZ_ID)
                        .with(jwt().jwt(j -> j.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(QUIZ_ID.toString()))
                .andExpect(jsonPath("$.questionCount").value(3))
                .andExpect(jsonPath("$.title").value("Quiz 1"));
    }

    @Test
    void visaoDoAlunoNaoIncluiCorrect() throws Exception {
        UUID questionId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        UUID optionId = UUID.randomUUID();
        Question question = new Question(questionId, COURSE_ID, "Q1",
                QuestionType.SINGLE_CHOICE, 1, ACTOR, Instant.now());
        QuestionVersion version = new QuestionVersion(versionId, questionId, 1, "Quanto?",
                List.of(new AnswerOption(optionId, "2", true, 0),
                        new AnswerOption(UUID.randomUUID(), "3", false, 1)),
                Instant.now());
        Attempt attempt = new Attempt(UUID.randomUUID(), QUIZ_ID, ACTOR, 1,
                AttemptStatus.IN_PROGRESS, List.of(questionId), Map.of(), Instant.now(),
                null, null, null, false);
        AttemptView view = new AttemptView(attempt, List.of(),
                List.of(new QuestionView(question, version)),
                List.of(new QuizQuestion(QUIZ_ID, questionId, versionId, 0, 1.0)));
        when(assessment.getAttempt(any(), any())).thenReturn(view);
        when(assessment.quizSummary(any(), any())).thenReturn(quiz());
        String body = mockMvc.perform(get("/api/v1/attempts/" + attempt.id())
                        .with(jwt().jwt(j -> j.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertFalse(body.contains("\"correct\""));
        org.junit.jupiter.api.Assertions.assertTrue(body.contains(optionId.toString()));
    }

    @Test
    void semTokenRetorna401() throws Exception {
        mockMvc.perform(get("/api/v1/quizzes/" + QUIZ_ID))
                .andExpect(status().isUnauthorized());
    }
}

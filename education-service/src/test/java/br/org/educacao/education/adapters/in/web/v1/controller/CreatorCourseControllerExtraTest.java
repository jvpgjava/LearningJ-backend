package br.org.educacao.education.adapters.in.web.v1.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.org.educacao.education.catalog.application.port.in.CreatorCourseUseCase;
import br.org.educacao.education.catalog.application.query.CourseDetail;
import br.org.educacao.education.catalog.domain.model.BlockKind;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.catalog.domain.model.Lesson;
import br.org.educacao.education.catalog.domain.model.LessonBlock;
import br.org.educacao.education.catalog.domain.model.LessonKind;
import br.org.educacao.education.catalog.domain.model.Module;
import br.org.educacao.education.shared.infrastructure.config.SecurityConfig;
import br.org.educacao.education.shared.infrastructure.web.GlobalExceptionHandler;
import java.util.List;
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

@WebMvcTest(controllers = CreatorCourseController.class,
        properties = "oidc.issuer-uri=http://localhost:18080/realms/learningj")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class CreatorCourseControllerExtraTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    CreatorCourseUseCase courses;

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
    private static final UUID MODULE_ID = UUID.randomUUID();
    private static final UUID LESSON_ID = UUID.randomUUID();

    private String base() {
        return "/api/v1/creator/courses/" + COURSE_ID;
    }

    private Course course() {
        return new Course(COURSE_ID, "java-basico", "Java Básico", CourseStatus.DRAFT);
    }

    @Test
    void listarPropriosRetorna200() throws Exception {
        when(courses.listOwnCourses(any())).thenReturn(List.of(course()));
        mockMvc.perform(get("/api/v1/creator/courses")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].slug").value("java-basico"));
    }

    @Test
    void buscarProprioRetornaDetalhe() throws Exception {
        CourseDetail detail = new CourseDetail(course(), null, List.of(), List.of(),
                List.of(), List.of(), null);
        when(courses.getOwnCourse(any(), any())).thenReturn(detail);
        mockMvc.perform(get(base())
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Java Básico"));
    }

    @Test
    void atualizarCursoRetorna200() throws Exception {
        when(courses.updateCourse(any(), any(), any())).thenReturn(course());
        mockMvc.perform(patch(base())
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Java Básico 2\",\"expectedVersion\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("java-basico"));
    }

    @Test
    void adicionarModuloSemPosicaoRetorna201() throws Exception {
        Module module = new Module(UUID.randomUUID(), COURSE_ID, "Módulo 1", 0, 0);
        when(courses.addModule(any(), any(), any())).thenReturn(module);
        mockMvc.perform(post(base() + "/modules")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Módulo 1\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Módulo 1"));
        verify(courses).addModule(any(), any(), any());
    }

    @Test
    void adicionarModuloComPosicaoRetorna201() throws Exception {
        Module module = new Module(UUID.randomUUID(), COURSE_ID, "Módulo 2", 2, 0);
        when(courses.addModule(any(), any(), any())).thenReturn(module);
        mockMvc.perform(post(base() + "/modules")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Módulo 2\",\"position\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.position").value(2));
    }

    @Test
    void atualizarModuloRetorna200() throws Exception {
        Module module = new Module(MODULE_ID, COURSE_ID, "Módulo 1", 0, 1);
        when(courses.updateModule(any(), any(), any(), any())).thenReturn(module);
        mockMvc.perform(patch(base() + "/modules/" + MODULE_ID)
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Módulo 1\",\"position\":0,\"expectedVersion\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    void excluirModuloRetorna204() throws Exception {
        mockMvc.perform(delete(base() + "/modules/" + MODULE_ID)
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isNoContent());
        verify(courses).deleteModule(any(), any(), any());
    }

    @Test
    void adicionarAulaRetorna201() throws Exception {
        Lesson lesson = new Lesson(UUID.randomUUID(), MODULE_ID, "Aula 1", 0,
                LessonKind.VIDEO, 0);
        when(courses.addLesson(any(), any(), any(), any())).thenReturn(lesson);
        mockMvc.perform(post(base() + "/modules/" + MODULE_ID + "/lessons")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Aula 1\",\"kind\":\"VIDEO\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("VIDEO"));
    }

    @Test
    void atualizarAulaRetorna200() throws Exception {
        Lesson lesson = new Lesson(LESSON_ID, MODULE_ID, "Aula 1", 0, LessonKind.TEXT, 1);
        when(courses.updateLesson(any(), any(), any(), any(), any())).thenReturn(lesson);
        mockMvc.perform(patch(base() + "/modules/" + MODULE_ID + "/lessons/" + LESSON_ID)
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Aula 1\",\"position\":0,\"kind\":\"TEXT\","
                                + "\"expectedVersion\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("TEXT"));
    }

    @Test
    void excluirAulaRetorna204() throws Exception {
        mockMvc.perform(delete(base() + "/modules/" + MODULE_ID + "/lessons/" + LESSON_ID)
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isNoContent());
        verify(courses).deleteLesson(any(), any(), any(), any());
    }

    @Test
    void adicionarBlocoRetorna201() throws Exception {
        LessonBlock block = new LessonBlock(UUID.randomUUID(), LESSON_ID,
                BlockKind.MARKDOWN, "# Olá", 0);
        when(courses.addBlock(any(), any(), any(), any(), any())).thenReturn(block);
        mockMvc.perform(post(base() + "/modules/" + MODULE_ID + "/lessons/" + LESSON_ID
                                + "/blocks")
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"kind\":\"MARKDOWN\",\"content\":\"# Olá\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("MARKDOWN"));
    }

    @Test
    void atualizarBlocoRetorna200() throws Exception {
        LessonBlock block = new LessonBlock(UUID.randomUUID(), LESSON_ID,
                BlockKind.CODE, "int x = 1;", 0);
        when(courses.updateBlock(any(), any(), any(), any(), any(), any()))
                .thenReturn(block);
        mockMvc.perform(patch(base() + "/modules/" + MODULE_ID + "/lessons/" + LESSON_ID
                                + "/blocks/" + block.id())
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"kind\":\"CODE\",\"content\":\"int x = 1;\",\"position\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("CODE"));
    }

    @Test
    void excluirBlocoRetorna204() throws Exception {
        mockMvc.perform(delete(base() + "/modules/" + MODULE_ID + "/lessons/" + LESSON_ID
                                + "/blocks/" + UUID.randomUUID())
                        .with(jwt().jwt(b -> b.subject(ACTOR.toString()))))
                .andExpect(status().isNoContent());
        verify(courses).deleteBlock(any(), any(), any(), any(), any());
    }
}

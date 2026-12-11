package br.org.educacao.education.authoring.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.educacao.education.authoring.application.port.in.AuthoringUseCase.ReviewCommand;
import br.org.educacao.education.authoring.application.port.out.AuthoringStore;
import br.org.educacao.education.authoring.domain.model.Review;
import br.org.educacao.education.authoring.domain.model.ReviewDecision;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.usecase.CourseAccess;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.shared.application.port.out.AuthorizationPort;
import br.org.educacao.education.shared.application.port.out.OutboxPort;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthoringServiceTest {

    @Mock
    CatalogStore catalog;

    @Mock
    AuthoringStore authoring;

    @Mock
    CourseAccess access;

    @Mock
    AuthorizationPort authorization;

    @Mock
    OutboxPort outbox;

    private final UUID actor = UUID.randomUUID();
    private final UUID reviewer = UUID.randomUUID();

    private AuthoringService service() {
        return new AuthoringService(catalog, authoring, access, authorization, outbox);
    }

    private Course course(CourseStatus status) {
        return new Course(UUID.randomUUID(), "java-basico", "Java", status);
    }

    @Test
    void enviarParaRevisaoTransicionaEgravaRevisao() {
        var service = service();
        Course draft = course(CourseStatus.DRAFT);
        when(access.requireCourse(draft.id())).thenReturn(draft);
        doNothing().when(access).requireEdit(actor, draft);
        when(authoring.nextRevisionVersion(draft.id())).thenReturn(1);
        Course updated = service.submitReview(actor, draft.id());
        assertEquals(CourseStatus.IN_REVIEW, updated.status());
        verify(catalog).updateCourseStatus(draft.id(), "IN_REVIEW", 1);
        verify(authoring).saveRevision(any());
    }

    @Test
    void revisarExigeCreatorReview() {
        var service = service();
        doThrow(new ForbiddenException("sem permissão para creator:review"))
                .when(authorization).require(reviewer, "creator:review", "GLOBAL", null);
        assertThrows(ForbiddenException.class, () -> service.reviewCourse(reviewer,
                UUID.randomUUID(), new ReviewCommand(ReviewDecision.APPROVE, null)));
    }

    @Test
    void aprovarTransicionaParaApproved() {
        var service = service();
        Course inReview = course(CourseStatus.IN_REVIEW);
        when(access.requireCourse(inReview.id())).thenReturn(inReview);
        Review review = service.reviewCourse(reviewer, inReview.id(),
                new ReviewCommand(ReviewDecision.APPROVE, "ok"));
        assertEquals(ReviewDecision.APPROVE, review.decision());
        verify(catalog).updateCourseStatus(inReview.id(), "APPROVED", 1);
    }

    @Test
    void rejeicaoSemParecerFalhaNoDominio() {
        var service = service();
        Course inReview = course(CourseStatus.IN_REVIEW);
        when(access.requireCourse(inReview.id())).thenReturn(inReview);
        assertThrows(IllegalArgumentException.class, () -> service.reviewCourse(reviewer,
                inReview.id(), new ReviewCommand(ReviewDecision.REJECT, null)));
    }

    @Test
    void publicarRascunhoEInvalido() {
        var service = service();
        Course draft = course(CourseStatus.DRAFT);
        when(access.requireCourse(draft.id())).thenReturn(draft);
        doNothing().when(access).requirePublish(actor, draft);
        assertThrows(ConflictException.class, () -> service.publishCourse(actor, draft.id()));
    }

    @Test
    void publicarAprovadoEmiteEvento() {
        var service = service();
        Course approved = course(CourseStatus.APPROVED);
        when(access.requireCourse(approved.id())).thenReturn(approved);
        doNothing().when(access).requirePublish(actor, approved);
        when(authoring.nextRevisionVersion(approved.id())).thenReturn(1);
        Course published = service.publishCourse(actor, approved.id());
        assertEquals(CourseStatus.PUBLISHED, published.status());
        verify(outbox).publish(eq(approved.id()), eq("course"),
                eq("education.course.published.v1"), any(String.class));
    }

    @Test
    void colaboradorSemPublishNaoPublica() {
        var service = service();
        Course approved = course(CourseStatus.APPROVED);
        when(access.requireCourse(approved.id())).thenReturn(approved);
        org.mockito.Mockito.doThrow(new ForbiddenException("sem permissão"))
                .when(access).requirePublish(actor, approved);
        assertThrows(ForbiddenException.class,
                () -> service.publishCourse(actor, approved.id()));
    }
}

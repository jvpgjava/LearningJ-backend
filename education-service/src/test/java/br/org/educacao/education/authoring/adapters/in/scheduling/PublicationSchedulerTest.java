package br.org.educacao.education.authoring.adapters.in.scheduling;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import br.org.educacao.education.authoring.application.port.in.AuthoringUseCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PublicationSchedulerTest {

    @Mock
    AuthoringUseCase authoring;

    @Test
    void publicaAgendados() {
        new PublicationScheduler(authoring).publishDue();
        verify(authoring).publishDueCourses();
    }

    @Test
    void falhaNaoDerrubaAgendador() {
        doThrow(new RuntimeException("banco fora")).when(authoring).publishDueCourses();
        new PublicationScheduler(authoring).publishDue();
        verify(authoring).publishDueCourses();
    }
}

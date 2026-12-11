package br.org.educacao.education.authoring.adapters.in.scheduling;

import br.org.educacao.education.authoring.application.port.in.AuthoringUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Publica cursos APPROVED cuja data agendada (UTC) já chegou. */
@Component
public class PublicationScheduler {

    private static final Logger log = LoggerFactory.getLogger(PublicationScheduler.class);

    private final AuthoringUseCase authoring;

    public PublicationScheduler(AuthoringUseCase authoring) {
        this.authoring = authoring;
    }

    @Scheduled(fixedDelayString = "${education.publication.check-delay-ms:60000}")
    public void publishDue() {
        try {
            authoring.publishDueCourses();
        } catch (Exception e) {
            log.warn("falha ao publicar cursos agendados: {}", e.toString());
        }
    }
}

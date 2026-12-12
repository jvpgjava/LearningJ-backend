package br.org.educacao.knowledge.adapters.in.web.v1.controller;

import br.org.educacao.knowledge.adapters.in.web.v1.dto.request.RetrievalRequest;
import br.org.educacao.knowledge.adapters.in.web.v1.dto.response.RetrievalResponse;
import br.org.educacao.knowledge.ingestion.application.port.in.IngestionUseCase;
import br.org.educacao.knowledge.retrieval.application.port.in.RetrievalUseCase;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Rotas internas (X-Service-Token). Nunca roteadas pelo gateway. */
@RestController
@RequestMapping("/internal/v1")
public class RetrievalController {

    private final RetrievalUseCase retrieval;
    private final IngestionUseCase ingestion;

    public RetrievalController(RetrievalUseCase retrieval, IngestionUseCase ingestion) {
        this.retrieval = retrieval;
        this.ingestion = ingestion;
    }

    @PostMapping("/retrieval")
    public RetrievalResponse retrieve(@Valid @RequestBody RetrievalRequest request) {
        return RetrievalResponse.from(retrieval.retrieve(request.actorId(), request.courseId(),
                request.lessonId(), request.organizationId(), request.query(),
                request.topKOrDefault()));
    }

    @GetMapping("/ingestion/metrics")
    public IngestionUseCase.IngestionMetrics metrics() {
        return ingestion.metrics();
    }
}

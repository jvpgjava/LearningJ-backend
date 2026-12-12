package br.org.educacao.knowledge.adapters.in.web.v1.controller;

import br.org.educacao.knowledge.adapters.in.web.v1.ActorResolver;
import br.org.educacao.knowledge.adapters.in.web.v1.dto.response.IndexStatusResponse;
import br.org.educacao.knowledge.adapters.in.web.v1.dto.response.ReindexResponse;
import br.org.educacao.knowledge.ingestion.application.port.in.IngestionUseCase;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class IndexStatusController {

    private final IngestionUseCase ingestion;

    public IndexStatusController(IngestionUseCase ingestion) {
        this.ingestion = ingestion;
    }

    @GetMapping("/api/v1/materials/{materialId}/index-status")
    public IndexStatusResponse indexStatus(Authentication authentication,
                                           @PathVariable UUID materialId) {
        return IndexStatusResponse.from(ingestion.indexStatus(
                ActorResolver.currentUserId(authentication), materialId));
    }

    @PostMapping("/api/v1/creator/materials/{materialId}/reindex")
    public ResponseEntity<ReindexResponse> reindex(Authentication authentication,
                                                   @PathVariable UUID materialId) {
        ReindexResponse response = ReindexResponse.from(ingestion.reindex(
                ActorResolver.currentUserId(authentication), materialId));
        return ResponseEntity.accepted()
                .location(URI.create(response.statusUrl()))
                .body(response);
    }
}

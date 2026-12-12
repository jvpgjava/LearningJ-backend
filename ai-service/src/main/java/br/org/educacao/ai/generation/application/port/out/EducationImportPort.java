package br.org.educacao.ai.generation.application.port.out;

import java.util.UUID;

/** Importa rascunho aprovado no education-service; nunca publica. */
public interface EducationImportPort {

    UUID importDraft(UUID actorId, UUID generationJobId, String kind, String contentJson,
                     String answerKeyJson);
}

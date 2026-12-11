package br.org.educacao.knowledge.ingestion.domain.model;

public enum DocumentState {
    RECEIVED,
    EXTRACTING,
    EMBEDDING,
    INDEXED,
    FAILED,
    REVOKED
}

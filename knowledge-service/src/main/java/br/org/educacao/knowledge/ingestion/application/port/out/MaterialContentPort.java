package br.org.educacao.knowledge.ingestion.application.port.out;

/**
 * Conteúdo do material a partir da storageKey de origem conhecida.
 * Nunca busca URL arbitrária: só a base de storage configurada pelo
 * operador. Falhas lançam UnavailableException ou
 * IllegalArgumentException (tamanho/formato de chave).
 */
public interface MaterialContentPort {

    byte[] fetch(String storageKey, long maxBytes);
}

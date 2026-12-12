package br.org.educacao.ai.shared.domain.exception;

public class QueueFullException extends RuntimeException {

    public QueueFullException(String message) {
        super(message);
    }
}

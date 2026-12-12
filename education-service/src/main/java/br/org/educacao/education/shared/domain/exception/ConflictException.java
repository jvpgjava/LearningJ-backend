package br.org.educacao.education.shared.domain.exception;

public class ConflictException extends RuntimeException {

    private final String code;

    public ConflictException(String message) {
        this("conflict", message);
    }

    public ConflictException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}

package br.org.educacao.education.shared.domain.exception;

public class UnavailableException extends RuntimeException {

    private final String code;

    public UnavailableException(String message) {
        this("unavailable", message);
    }

    public UnavailableException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}

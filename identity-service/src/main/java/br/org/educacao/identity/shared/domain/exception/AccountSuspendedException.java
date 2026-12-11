package br.org.educacao.identity.shared.domain.exception;

public class AccountSuspendedException extends RuntimeException {
    public AccountSuspendedException() {
        super("conta suspensa");
    }
}

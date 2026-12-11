package br.org.educacao.identity.shared.domain.exception;

public class AccountDeletedException extends RuntimeException {
    public AccountDeletedException() {
        super("conta excluída");
    }
}

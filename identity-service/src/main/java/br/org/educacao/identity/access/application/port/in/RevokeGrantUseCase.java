package br.org.educacao.identity.access.application.port.in;

import java.util.UUID;

public interface RevokeGrantUseCase {

    void revoke(UUID grantorId, UUID grantId);
}

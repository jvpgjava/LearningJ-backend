package br.org.educacao.identity.access.application.port.in;

import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.access.domain.model.ScopeType;
import java.time.Instant;
import java.util.UUID;

/**
 * Concessão mediada pelo sistema (aprovação de pedido de criador, aceite de
 * convite): a autorização já foi verificada pelo fluxo que a originou, por
 * isso não passa pela checagem de delegação interativa.
 */
public interface SystemGrantUseCase {

    Grant grant(UUID actorId, UUID targetUserId, String roleCode,
                ScopeType scopeType, UUID scopeId, Instant startsAt, Instant expiresAt);
}

package br.org.educacao.identity.profile.application.usecase;

import br.org.educacao.identity.profile.application.port.in.SyncProfileUseCase;
import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.application.port.out.OutboxPort;
import br.org.educacao.identity.shared.domain.exception.AccountDeletedException;
import br.org.educacao.identity.shared.domain.exception.AccountSuspendedException;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sincronização idempotente de perfil no primeiro acesso autenticado:
 * cria o perfil na primeira vez, atualiza o nome exibido quando muda e
 * bloqueia contas suspensas ou excluídas. Concorrência na criação é
 * resolvida pela unicidade (issuer, subject): a segunda tentativa relê.
 */
@Service
public class SyncProfileService implements SyncProfileUseCase {

    private final UserProfileRepository profiles;
    private final OutboxPort outbox;

    public SyncProfileService(UserProfileRepository profiles, OutboxPort outbox) {
        this.profiles = profiles;
        this.outbox = outbox;
    }

    @Override
    @Transactional
    public UserProfile sync(String issuer, String subject, String displayName) {
        return profiles.findByIssuerAndSubject(issuer, subject)
                .map(existing -> refresh(existing, displayName))
                .orElseGet(() -> create(issuer, subject, displayName));
    }

    private UserProfile refresh(UserProfile existing, String displayName) {
        if (existing.isSuspended()) {
            throw new AccountSuspendedException();
        }
        if (existing.isDeleted()) {
            throw new AccountDeletedException();
        }
        if (displayName != null && !displayName.isBlank()
                && !displayName.equals(existing.displayName())) {
            return profiles.save(existing.rename(displayName));
        }
        return existing;
    }

    private UserProfile create(String issuer, String subject, String displayName) {
        UserProfile created = new UserProfile(UUID.randomUUID(), issuer, subject,
                displayName, ProfileStatus.ACTIVE);
        try {
            created = profiles.save(created);
        } catch (DataIntegrityViolationException e) {
            // corrida com outra criação: relê o perfil já persistido
            created = profiles.findByIssuerAndSubject(issuer, subject)
                    .orElseThrow(() -> e);
            return refresh(created, displayName);
        }
        outbox.publish("identity.user.registered.v1", created.id(), "user_profile",
                Map.of("userId", created.id().toString(), "status", created.status().name()),
                null);
        return created;
    }
}

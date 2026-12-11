package br.org.educacao.identity.profile.adapters.out.persistence;

import br.org.educacao.identity.profile.adapters.out.persistence.entity.UserProfileEntity;
import br.org.educacao.identity.profile.adapters.out.persistence.repository.UserProfileJpaRepository;
import br.org.educacao.identity.profile.application.port.out.UserProfileRepository;
import br.org.educacao.identity.profile.domain.model.ProfileStatus;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import br.org.educacao.identity.shared.application.port.out.PageResult;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

@Component
public class UserProfileRepositoryAdapter implements UserProfileRepository {

    private static final Set<String> ALLOWED_SORTS = Set.of("createdAt", "displayName", "status");

    private final UserProfileJpaRepository jpa;

    public UserProfileRepositoryAdapter(UserProfileJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<UserProfile> findByIssuerAndSubject(String issuer, String subject) {
        return jpa.findByIssuerAndSubject(issuer, subject).map(this::toDomain);
    }

    @Override
    public Optional<UserProfile> findById(UUID id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public UserProfile save(UserProfile profile) {
        UserProfileEntity entity = jpa.findById(profile.id())
                .orElseGet(() -> new UserProfileEntity(profile.id(), profile.issuer(),
                        profile.subject(), profile.displayName(), profile.status(),
                        profile.accessRevision()));
        entity.setDisplayName(profile.displayName());
        entity.setStatus(profile.status());
        entity.setAccessRevision(profile.accessRevision());
        return toDomain(jpa.save(entity));
    }

    @Override
    public void incrementAccessRevision(UUID userId) {
        jpa.incrementAccessRevision(userId);
    }

    @Override
    public PageResult<UserProfile> findPage(String status, int page, int size, String sort) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        String[] parts = (sort == null ? "createdAt,desc" : sort).split(",", 2);
        String property = ALLOWED_SORTS.contains(parts[0]) ? parts[0] : "createdAt";
        Sort.Direction direction = parts.length > 1 && parts[1].equalsIgnoreCase("asc")
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        var pageable = PageRequest.of(safePage, safeSize, Sort.by(direction, property));
        var result = status == null || status.isBlank()
                ? jpa.findAll(pageable)
                : jpa.findByStatus(ProfileStatus.valueOf(status), pageable);
        List<UserProfile> items = result.getContent().stream().map(this::toDomain).toList();
        return new PageResult<>(items, result.getTotalElements(), safePage, safeSize);
    }

    private UserProfile toDomain(UserProfileEntity entity) {
        return new UserProfile(entity.getId(), entity.getIssuer(), entity.getSubject(),
                entity.getDisplayName(), entity.getStatus(), entity.getAccessRevision());
    }
}

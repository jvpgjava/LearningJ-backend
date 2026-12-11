package br.org.educacao.identity.audit.application.port.in;

import br.org.educacao.identity.access.domain.model.Grant;
import br.org.educacao.identity.audit.domain.model.AuditEntry;
import br.org.educacao.identity.creator.domain.model.CreatorApplication;
import br.org.educacao.identity.organization.domain.model.Membership;
import br.org.educacao.identity.profile.domain.model.UserProfile;
import java.util.List;

public interface PrivacyUseCase {

    UserExport exportData(java.util.UUID userId);

    void erase(java.util.UUID adminId, java.util.UUID userId);

    void eraseSelf(java.util.UUID userId);

    UserProfile suspend(java.util.UUID adminId, java.util.UUID userId);

    UserProfile reactivate(java.util.UUID adminId, java.util.UUID userId);

    record UserExport(UserProfile profile, List<Grant> grants, List<Membership> memberships,
                      List<CreatorApplication> applications, List<AuditEntry> auditTrail) {
    }
}

package br.org.educacao.identity.profile.adapters.in.web.v1.dto.response;

import br.org.educacao.identity.audit.application.port.in.PrivacyUseCase.UserExport;
import java.util.List;

public record UserExportResponse(ProfileResponse profile, List<String> grants,
                                 List<String> memberships, List<String> applications,
                                 List<String> auditTrail) {

    public static UserExportResponse from(UserExport export) {
        return new UserExportResponse(
                ProfileResponse.from(export.profile()),
                export.grants().stream()
                        .map(g -> g.roleCode() + "@" + g.scopeType()
                                + (g.scopeId() == null ? "" : ":" + g.scopeId()))
                        .toList(),
                export.memberships().stream()
                        .map(m -> m.organizationId() + ":" + m.role())
                        .toList(),
                export.applications().stream()
                        .map(a -> a.requestedRole() + ":" + a.status().name())
                        .toList(),
                export.auditTrail().stream()
                        .map(a -> a.occurredAt() + " " + a.action() + " " + a.targetType())
                        .toList());
    }
}

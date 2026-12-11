package br.org.educacao.education.adapters.in.web.v1.dto.request;

public record UpdateCollaboratorRequest(
        Boolean canEdit,
        Boolean canPublish) {
}

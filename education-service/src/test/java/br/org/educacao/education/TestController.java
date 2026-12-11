package br.org.educacao.education;

import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import br.org.educacao.education.shared.domain.exception.UnavailableException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class TestController {

    @PostMapping("/test/validation")
    String validate(@Valid @RequestBody TestRequest request) {
        return request.name();
    }

    @PostMapping("/test/error")
    String error() {
        throw new IllegalStateException("segredo interno que nao pode vazar");
    }

    @GetMapping("/test/forbidden")
    String forbidden() {
        throw new ForbiddenException("sem permissão");
    }

    @GetMapping("/test/not-found")
    String notFound() {
        throw new NotFoundException("não encontrado");
    }

    @GetMapping("/test/conflict")
    String conflict() {
        throw new ConflictException("conflito");
    }

    @GetMapping("/test/unavailable")
    String unavailable() {
        throw new UnavailableException("indisponível");
    }

    record TestRequest(@NotBlank String name) {
    }
}

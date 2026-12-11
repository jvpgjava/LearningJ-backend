package br.org.educacao.knowledge;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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

    record TestRequest(@NotBlank String name) {
    }
}

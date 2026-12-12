package br.org.educacao.education.shared.infrastructure.web;

import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.ForbiddenException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import br.org.educacao.education.shared.domain.exception.UnavailableException;
import jakarta.validation.ConstraintViolationException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleValidation() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Requisição inválida");
        problem.setTitle("Validação falhou");
        problem.setProperty("code", "validation_failed");
        problem.setProperty("traceId", newTraceId());
        return problem;
    }

    @ExceptionHandler({ConstraintViolationException.class, HttpMessageNotReadableException.class,
            IllegalArgumentException.class})
    ProblemDetail handleBadRequest() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Requisição inválida");
        problem.setProperty("code", "bad_request");
        problem.setProperty("traceId", newTraceId());
        return problem;
    }

    @ExceptionHandler(ForbiddenException.class)
    ProblemDetail handleForbidden() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Sem permissão");
        problem.setProperty("code", "forbidden");
        problem.setProperty("traceId", newTraceId());
        return problem;
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail handleNotFound() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Não encontrado");
        problem.setProperty("code", "not_found");
        problem.setProperty("traceId", newTraceId());
        return problem;
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail handleConflict(ConflictException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Conflito");
        problem.setProperty("code", exception.code());
        problem.setProperty("traceId", newTraceId());
        return problem;
    }

    @ExceptionHandler(UnavailableException.class)
    ProblemDetail handleUnavailable(UnavailableException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "Serviço indisponível");
        problem.setProperty("code", exception.code());
        problem.setProperty("traceId", newTraceId());
        return problem;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno");
        problem.setProperty("code", "internal_error");
        problem.setProperty("traceId", newTraceId());
        return problem;
    }

    private static String newTraceId() {
        return UUID.randomUUID().toString();
    }
}

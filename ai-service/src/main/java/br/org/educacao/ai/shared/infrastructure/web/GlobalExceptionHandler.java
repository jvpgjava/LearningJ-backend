package br.org.educacao.ai.shared.infrastructure.web;

import br.org.educacao.ai.shared.domain.exception.ConflictException;
import br.org.educacao.ai.shared.domain.exception.ForbiddenException;
import br.org.educacao.ai.shared.domain.exception.NotFoundException;
import br.org.educacao.ai.shared.domain.exception.QuotaExceededException;
import br.org.educacao.ai.shared.domain.exception.QueueFullException;
import br.org.educacao.ai.shared.domain.exception.UnavailableException;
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
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Requisição inválida");
        problem.setTitle("Validação falhou");
        problem.setProperty("code", "validation_failed");
        problem.setProperty("traceId", newTraceId());
        return problem;
    }

    @ExceptionHandler({ConstraintViolationException.class, HttpMessageNotReadableException.class,
            IllegalArgumentException.class})
    ProblemDetail handleBadRequest() {
        return problem(HttpStatus.BAD_REQUEST, "Requisição inválida", "bad_request");
    }

    @ExceptionHandler(ForbiddenException.class)
    ProblemDetail handleForbidden() {
        return problem(HttpStatus.FORBIDDEN, "Sem permissão", "forbidden");
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail handleNotFound() {
        return problem(HttpStatus.NOT_FOUND, "Não encontrado", "not_found");
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail handleConflict(ConflictException exception) {
        return problem(HttpStatus.CONFLICT, "Conflito", exception.code());
    }

    @ExceptionHandler(QuotaExceededException.class)
    ProblemDetail handleQuota() {
        return problem(HttpStatus.TOO_MANY_REQUESTS, "Limite excedido", "quota_exceeded");
    }

    @ExceptionHandler(QueueFullException.class)
    ProblemDetail handleQueueFull() {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Fila cheia, tente novamente",
                "queue_full");
    }

    @ExceptionHandler(UnavailableException.class)
    ProblemDetail handleUnavailable(UnavailableException exception) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Serviço indisponível", exception.code());
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected() {
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", "internal_error");
    }

    private static ProblemDetail problem(HttpStatus status, String detail, String code) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        problem.setProperty("traceId", newTraceId());
        return problem;
    }

    private static String newTraceId() {
        return UUID.randomUUID().toString();
    }
}

package dev.incidentplatform.api;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import dev.incidentplatform.investigation.FieldViolation;
import dev.incidentplatform.investigation.InvestigationNotFoundException;
import dev.incidentplatform.investigation.QueueFullException;
import dev.incidentplatform.investigation.RequestValidationException;
import dev.incidentplatform.investigation.ReviewConflictException;

/** Maps exceptions to RFC 9457 Problem Details with a consistent shape (docs/API_SPECIFICATION.md). */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final String TYPE_BASE = "https://incident-platform.local/problems/";

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> beanValidation(MethodArgumentNotValidException ex) {
        List<FieldViolation> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new FieldViolation(fe.getField(), fe.getDefaultMessage()))
                .toList();
        return validation(errors);
    }

    @ExceptionHandler(RequestValidationException.class)
    ResponseEntity<ProblemDetail> domainValidation(RequestValidationException ex) {
        return validation(ex.violations());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemDetail> unreadable(HttpMessageNotReadableException ex) {
        // Do not echo parser internals back to the client.
        return problem(HttpStatus.BAD_REQUEST, "malformed-request", "Malformed request",
                "Request body is not valid JSON for this endpoint", Map.of());
    }

    @ExceptionHandler(InvestigationNotFoundException.class)
    ResponseEntity<ProblemDetail> notFound(InvestigationNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "not-found", "Investigation not found", ex.getMessage(), Map.of());
    }

    @ExceptionHandler(ReviewConflictException.class)
    ResponseEntity<ProblemDetail> conflict(ReviewConflictException ex) {
        return problem(HttpStatus.CONFLICT, "conflict", "Review not allowed", ex.getMessage(), Map.of());
    }

    @ExceptionHandler(QueueFullException.class)
    ResponseEntity<ProblemDetail> queueFull(QueueFullException ex) {
        var response = problem(HttpStatus.TOO_MANY_REQUESTS, "queue-full", "Too many investigations",
                ex.getMessage(), Map.of());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, "10")
                .body(response.getBody());
    }

    private ResponseEntity<ProblemDetail> validation(List<FieldViolation> errors) {
        String detail = errors.isEmpty() ? "Invalid request"
                : errors.get(0).field() + " " + errors.get(0).message();
        return problem(HttpStatus.BAD_REQUEST, "validation", "Invalid request", detail, Map.of("errors", errors));
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatus status, String type, String title, String detail,
                                                  Map<String, Object> extra) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setType(URI.create(TYPE_BASE + type));
        pd.setTitle(title);
        pd.setProperty("correlationId", MDC.get(CorrelationIdFilter.MDC_KEY));
        extra.forEach(pd::setProperty);
        return ResponseEntity.status(status).body(pd);
    }
}

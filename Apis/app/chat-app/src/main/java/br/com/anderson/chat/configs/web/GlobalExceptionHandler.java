package br.com.anderson.chat.configs.web;

import br.com.anderson.chat.shared.database.ConstraintMessages;
import br.com.anderson.chat.shared.database.DatabaseConstraintHandler;
import br.com.anderson.chat.shared.result.Result;
import br.com.anderson.chat.shared.web.ResponseHTTP;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String DEFAULT_ERROR_MESSAGE = "Request could not be processed";

    private final Map<String, String> constraintMessages;
    private final ObjectProvider<Tracer> tracer;


    public GlobalExceptionHandler(List<ConstraintMessages> providers, ObjectProvider<Tracer> tracer) {
        Map<String, String> merged = new HashMap<>();
        for (ConstraintMessages provider : providers) {
            provider.messages().forEach((constraint, message) -> {
                String previous = merged.putIfAbsent(constraint, message);
                if (previous != null && !previous.equals(message)) {
                    throw new IllegalStateException("Duplicate constraint message for " + constraint);
                }
            });
        }
        this.constraintMessages = Map.copyOf(merged);
        this.tracer = tracer;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ResponseHTTP<Void>> handleDataIntegrity(DataIntegrityViolationException e) {
        Result<Void> result = DatabaseConstraintHandler.handle(e, constraintMessages);
        return toResponse(result);
    }


    @ExceptionHandler(AuthenticationCredentialsNotFoundException.class)
    public ResponseEntity<ResponseHTTP<Void>> handleUnauthenticated(AuthenticationCredentialsNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ResponseHTTP.error(ex.getMessage(), currentTraceId(), Map.of()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ResponseHTTP<Void>> handleForbidden(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ResponseHTTP.error(ex.getMessage(), currentTraceId(), Map.of()));
    }

    private ResponseEntity<ResponseHTTP<Void>> toResponse(Result<?> result) {
        HttpStatus status = HttpStatus.valueOf(result.getStatus());
        String message = result.getFirstError() == null ? DEFAULT_ERROR_MESSAGE : result.getFirstError();
        Map<String, List<String>> errors = result.hasValidationErrors() ? result.getValidationErrors() : null;

        ResponseHTTP<Void> body = ResponseHTTP.error(message, currentTraceId(), errors);
        return ResponseEntity.status(status).body(body);
    }

    private String currentTraceId() {
        Tracer current = tracer.getIfAvailable();
        if (current != null) {
            Span span = current.currentSpan();
            if (span != null) {
                return span.context().traceId();
            }
        }
        return UUID.randomUUID().toString();
    }
}
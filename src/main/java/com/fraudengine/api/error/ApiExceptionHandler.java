package com.fraudengine.api.error;

import com.fraudengine.application.exception.DuplicateRuleException;
import com.fraudengine.application.exception.DuplicateTransactionException;
import com.fraudengine.application.exception.InvalidRuleException;
import com.fraudengine.application.exception.ReviewConflictException;
import com.fraudengine.application.exception.RuleNotFoundException;
import com.fraudengine.application.exception.TransactionNotFoundException;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Translates validation and domain exceptions into HTTP responses with consistent error details.
 */
@RestControllerAdvice
@Slf4j
public class ApiExceptionHandler {
  /** Identifies an invalid request field and the message returned to the caller. */
  public record FieldValidationError(String field, String message) {}

  /** Groups field violations from a single invalid request. */
  public record ValidationError(
      Instant timestamp, int status, String message, List<FieldValidationError> errors) {}

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<ValidationError> invalidRequest(MethodArgumentNotValidException ex) {
    log.debug("Request validation failed: errorCount={}", ex.getErrorCount());
    var fieldErrors = ex.getBindingResult().getFieldErrors();
    var errors =
        fieldErrors.stream()
            .filter(
                error ->
                    !("Pattern".equals(error.getCode())
                        && fieldErrors.stream()
                            .anyMatch(
                                other ->
                                    other.getField().equals(error.getField())
                                        && "NotBlank".equals(other.getCode()))))
            .map(error -> new FieldValidationError(error.getField(), error.getDefaultMessage()))
            .distinct()
            .sorted(
                Comparator.comparing(FieldValidationError::field)
                    .thenComparing(FieldValidationError::message))
            .toList();
    return ResponseEntity.badRequest()
        .body(new ValidationError(Instant.now(), 400, "Request validation failed", errors));
  }

  @ExceptionHandler({TransactionNotFoundException.class, RuleNotFoundException.class})
  ResponseEntity<ApiError> notFound(RuntimeException ex) {
    return error(HttpStatus.NOT_FOUND, ex.getMessage());
  }

  @ExceptionHandler({
    DuplicateTransactionException.class,
    DuplicateRuleException.class,
    ReviewConflictException.class
  })
  ResponseEntity<ApiError> duplicate(RuntimeException ex) {
    log.info("Request conflict: type={}", ex.getClass().getSimpleName());
    return error(HttpStatus.CONFLICT, ex.getMessage());
  }

  @ExceptionHandler(InvalidRuleException.class)
  ResponseEntity<ApiError> invalidRule(InvalidRuleException ex) {
    return error(HttpStatus.BAD_REQUEST, ex.getMessage());
  }

  private ResponseEntity<ApiError> error(HttpStatus status, String message) {
    return ResponseEntity.status(status).body(new ApiError(Instant.now(), status.value(), message));
  }
}

package com.example.fraud.api.error;

import com.example.fraud.application.exception.DuplicateRuleException;
import com.example.fraud.application.exception.DuplicateTransactionException;
import com.example.fraud.application.exception.InvalidRuleException;
import com.example.fraud.application.exception.RuleNotFoundException;
import com.example.fraud.application.exception.TransactionNotFoundException;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {
  @ExceptionHandler({TransactionNotFoundException.class, RuleNotFoundException.class})
  ResponseEntity<ApiError> notFound(RuntimeException ex) {
    return error(HttpStatus.NOT_FOUND, ex.getMessage());
  }

  @ExceptionHandler({DuplicateTransactionException.class, DuplicateRuleException.class})
  ResponseEntity<ApiError> duplicate(RuntimeException ex) {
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

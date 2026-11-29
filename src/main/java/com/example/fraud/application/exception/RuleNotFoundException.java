package com.example.fraud.application.exception;

import java.util.UUID;

public class RuleNotFoundException extends RuntimeException {
  public RuleNotFoundException(UUID id) {
    super("Fraud rule not found: " + id);
  }
}

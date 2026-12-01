package com.fraudengine.application.exception;

import java.util.UUID;

/** Signals that the requested rule ID has no stored definition. */
public class RuleNotFoundException extends RuntimeException {
  public RuleNotFoundException(UUID id) {
    super("Fraud rule not found: " + id);
  }
}

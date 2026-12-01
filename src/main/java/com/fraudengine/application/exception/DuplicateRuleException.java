package com.fraudengine.application.exception;

/** Signals that a rule code is already assigned to an existing definition. */
public class DuplicateRuleException extends RuntimeException {
  public DuplicateRuleException(String code) {
    super("Fraud rule code already exists: " + code);
  }
}

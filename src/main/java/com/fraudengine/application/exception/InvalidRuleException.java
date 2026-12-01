package com.fraudengine.application.exception;

/** Identifies an invalid rule definition that the caller must correct before saving. */
public class InvalidRuleException extends RuntimeException {
  public InvalidRuleException(String message) {
    super(message);
  }
}

package com.example.fraud.application.exception;

public class DuplicateRuleException extends RuntimeException {
  public DuplicateRuleException(String code) {
    super("Fraud rule code already exists: " + code);
  }
}

package com.example.fraud.application.exception;

public class DuplicateTransactionException extends RuntimeException {
  public DuplicateTransactionException(String externalId) {
    super("Transaction already processed: " + externalId);
  }
}

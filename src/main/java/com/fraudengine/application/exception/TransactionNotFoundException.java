package com.fraudengine.application.exception;

import java.util.UUID;

/** Signals that the requested transaction ID has no stored transaction. */
public class TransactionNotFoundException extends RuntimeException {
  public TransactionNotFoundException(UUID id) {
    super("Transaction not found: " + id);
  }
}

package com.fraudengine.application.exception;

/**
 * Signals an existing external ID. The submission endpoint checks the saved transaction before
 * resolving the retry.
 */
public class DuplicateTransactionException extends RuntimeException {
  public DuplicateTransactionException(String externalId) {
    super(
        "External transaction ID is already used for different transaction details: " + externalId);
  }
}

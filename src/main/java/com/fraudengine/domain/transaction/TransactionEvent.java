package com.fraudengine.domain.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Carries the submitted transaction and server-derived customer history into rule evaluation. */
public record TransactionEvent(
    UUID id,
    String externalTransactionId,
    String customerId,
    TransactionCategory category,
    BigDecimal amount,
    String currency,
    String merchantName,
    String countryCode,
    Instant occurredAt,
    Map<String, String> attributes,
    long previousTransactionCount) {
  public TransactionEvent(
      UUID id,
      String externalTransactionId,
      String customerId,
      TransactionCategory category,
      BigDecimal amount,
      String currency,
      String merchantName,
      String countryCode,
      Instant occurredAt,
      Map<String, String> attributes) {
    this(
        id,
        externalTransactionId,
        customerId,
        category,
        amount,
        currency,
        merchantName,
        countryCode,
        occurredAt,
        attributes,
        0);
  }

  public TransactionEvent {
    attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
  }
}

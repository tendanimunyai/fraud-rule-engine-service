package com.example.fraud.domain.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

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
    Map<String, String> attributes) {
  public TransactionEvent {
    attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
  }
}

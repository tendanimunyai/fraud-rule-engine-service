package com.fraudengine.domain.transaction;

/** Transaction types accepted by the API and available to category-based rules. */
public enum TransactionCategory {
  CARD_PAYMENT,
  TRANSFER,
  CASH_WITHDRAWAL
}

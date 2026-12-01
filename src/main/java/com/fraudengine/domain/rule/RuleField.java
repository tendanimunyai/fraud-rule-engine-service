package com.fraudengine.domain.rule;

/** Transaction attributes that can be used in a database-managed fraud rule. */
public enum RuleField {
  AMOUNT,
  COUNTRY_CODE,
  CATEGORY,
  CURRENCY,
  MERCHANT_NAME,
  CUSTOMER_ID,
  CUSTOMER_PREVIOUS_TRANSACTION_COUNT,
  ATTRIBUTE
}

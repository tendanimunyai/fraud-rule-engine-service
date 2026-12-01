package com.fraudengine.domain.rule;

/** Operators supported by the fraud rule engine. */
public enum ComparisonOperator {
  EQUALS,
  IN,
  GREATER_THAN,
  GREATER_THAN_OR_EQUAL,
  LESS_THAN,
  LESS_THAN_OR_EQUAL,
  CONTAINS;

  /** Numeric operators require a decimal rule value and a numeric transaction field. */
  public boolean isNumeric() {
    return switch (this) {
      case GREATER_THAN, GREATER_THAN_OR_EQUAL, LESS_THAN, LESS_THAN_OR_EQUAL -> true;
      default -> false;
    };
  }
}

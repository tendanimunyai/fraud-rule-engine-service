package com.example.fraud.domain.rule;

/** Operators supported by the database rule engine. */
public enum ComparisonOperator {
  EQUALS,
  IN,
  GREATER_THAN,
  GREATER_THAN_OR_EQUAL,
  LESS_THAN,
  LESS_THAN_OR_EQUAL,
  CONTAINS
}

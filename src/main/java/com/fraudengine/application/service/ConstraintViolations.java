package com.fraudengine.application.service;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Recognizes expected uniqueness failures so unrelated database errors retain their original cause.
 */
final class ConstraintViolations {
  private ConstraintViolations() {}

  static boolean isUniqueConstraint(DataIntegrityViolationException error, String name) {
    // Only the expected unique constraint represents a duplicate; propagate all other failures.
    for (Throwable cause = error; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException violation
          && "23505".equals(violation.getSQLState())
          && name.equalsIgnoreCase(violation.getConstraintName())) return true;
    }
    return false;
  }

  // H2 generates a constraint name, but reports the indexed table and column in its error.
  static boolean isH2TransactionExternalIdConflict(DataIntegrityViolationException error) {
    for (Throwable cause = error; cause != null; cause = cause.getCause()) {
      if (cause instanceof java.sql.SQLException sql
          && sql.getClass().getName().startsWith("org.h2.")
          && "23505".equals(sql.getSQLState())
          && sql.getMessage() != null
          && sql.getMessage().contains(".TRANSACTION_EVENT(EXTERNAL_TRANSACTION_ID ")) return true;
    }
    return false;
  }
}

package com.fraudengine.domain.assessment;

/** Tracks review progress separately from the payment decision and original fraud flag. */
public enum ReviewStatus {
  NOT_REQUIRED,
  PENDING,
  COMPLETED,
  LEGACY
}

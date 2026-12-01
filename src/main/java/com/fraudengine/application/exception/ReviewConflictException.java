package com.fraudengine.application.exception;

/** Signals that the requested review cannot be applied to the assessment in its current state. */
public class ReviewConflictException extends RuntimeException {
  public ReviewConflictException(String message) {
    super(message);
  }
}

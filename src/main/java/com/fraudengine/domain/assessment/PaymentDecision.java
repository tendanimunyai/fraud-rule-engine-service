package com.fraudengine.domain.assessment;

/** An instruction to the calling payment system, not confirmation of a payment action. */
public enum PaymentDecision {
  ALLOW,
  REVIEW,
  DECLINE
}

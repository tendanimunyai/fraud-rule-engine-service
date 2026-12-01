package com.fraudengine.api.transaction;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Captures a reviewer's decision and the explanation recorded in the assessment audit trail. */
public record ReviewRequest(
    @NotNull Outcome outcome,
    @NotBlank @Size(max = 100) String reviewer,
    @NotBlank @Size(max = 500) String reason) {
  /** Reviewer choices that resolve a pending assessment. */
  public enum Outcome {
    APPROVE,
    REJECT
  }
}

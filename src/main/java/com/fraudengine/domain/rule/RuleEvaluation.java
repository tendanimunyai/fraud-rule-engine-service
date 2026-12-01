package com.fraudengine.domain.rule;

/** A single, explainable outcome from evaluating a fraud rule. */
public record RuleEvaluation(
    String ruleCode, boolean triggered, String reason, String ruleSnapshot) {
  public RuleEvaluation(String ruleCode, boolean triggered, String reason) {
    this(ruleCode, triggered, reason, null);
  }
}

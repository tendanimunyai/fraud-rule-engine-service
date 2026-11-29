package com.example.fraud.domain.rule;

/** A single, explainable outcome from evaluating a fraud rule. */
public record RuleEvaluation(String ruleCode, boolean triggered, String reason) {}

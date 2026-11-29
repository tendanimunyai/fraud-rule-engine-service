package com.example.fraud.application.rule.evaluation;

import com.example.fraud.application.rule.condition.RuleConditionMatcher;
import com.example.fraud.domain.rule.RuleEvaluation;
import com.example.fraud.domain.transaction.TransactionEvent;
import com.example.fraud.persistence.rule.RuleDefinitionEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Evaluates one complete rule definition by requiring all its conditions to match. */
@Component
@RequiredArgsConstructor
public class RuleDefinitionEvaluator {
  private final RuleConditionMatcher conditionMatcher;

  public RuleEvaluation evaluate(RuleDefinitionEntity rule, TransactionEvent event) {
    // Conditions within one rule are ANDed: every condition must match to trigger it.
    boolean triggered =
        rule.getConditions().stream()
            .allMatch(condition -> conditionMatcher.matches(condition, event));
    return new RuleEvaluation(
        rule.getCode(), triggered, triggered ? rule.getReasonTemplate() : null);
  }
}

package com.fraudengine.application.rule.evaluation;

import com.fraudengine.application.rule.source.ActiveRuleProvider;
import com.fraudengine.domain.assessment.FraudAssessment;
import com.fraudengine.domain.rule.RuleEvaluation;
import com.fraudengine.domain.transaction.TransactionEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Coordinates database-sourced rules and rule-definition evaluation. */
@Component
@RequiredArgsConstructor
public class DatabaseBackedRuleEvaluator implements RuleEvaluator {
  private final ActiveRuleProvider ruleProvider;
  private final RuleDefinitionEvaluator definitionEvaluator;

  @Override
  public FraudAssessment assess(TransactionEvent event) {
    // The provider returns rules in code order so every event records decisions consistently.
    var evaluations =
        ruleProvider.activeRules().stream()
            .map(rule -> definitionEvaluator.evaluate(rule, event))
            .toList();

    return new FraudAssessment(
        evaluations.stream().anyMatch(RuleEvaluation::triggered), evaluations);
  }
}

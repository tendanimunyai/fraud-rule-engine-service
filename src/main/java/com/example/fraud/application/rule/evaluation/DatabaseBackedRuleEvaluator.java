package com.example.fraud.application.rule.evaluation;

import com.example.fraud.application.rule.source.ActiveRuleProvider;
import com.example.fraud.domain.assessment.FraudAssessment;
import com.example.fraud.domain.rule.RuleEvaluation;
import com.example.fraud.domain.transaction.TransactionEvent;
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

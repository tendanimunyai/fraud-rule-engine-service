package com.fraudengine.application.rule.evaluation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraudengine.api.rule.FraudRuleResponse;
import com.fraudengine.application.rule.condition.RuleConditionMatcher;
import com.fraudengine.domain.rule.RuleEvaluation;
import com.fraudengine.domain.transaction.TransactionEvent;
import com.fraudengine.persistence.rule.RuleDefinitionEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Evaluates one complete rule definition by requiring all its conditions to match. */
@Component
@RequiredArgsConstructor
public class RuleDefinitionEvaluator {
  private final RuleConditionMatcher conditionMatcher;
  private final ObjectMapper objectMapper;

  public RuleEvaluation evaluate(RuleDefinitionEntity rule, TransactionEvent event) {
    // Conditions within one rule are ANDed: every condition must match to trigger it.
    boolean triggered =
        rule.getConditions().stream()
            .allMatch(condition -> conditionMatcher.matches(condition, event));
    try {
      // Preserve the definition used for this decision even if the rule is edited later.
      return new RuleEvaluation(
          rule.getCode(),
          triggered,
          triggered ? matchedReason(rule) : null,
          objectMapper.writeValueAsString(FraudRuleResponse.from(rule)));
    } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
      throw new IllegalStateException("Could not record the evaluated rule", ex);
    }
  }

  private String matchedReason(RuleDefinitionEntity rule) {
    var conditions = rule.getConditions();
    String details =
        conditions.stream()
            .limit(5)
            .map(
                condition ->
                    condition.getField().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ')
                        + " "
                        + switch (condition.getOperator()) {
                          case EQUALS -> "equals";
                          case IN -> "is one of";
                          case CONTAINS -> "contains";
                          case GREATER_THAN -> "is greater than";
                          case GREATER_THAN_OR_EQUAL -> "is greater than or equal to";
                          case LESS_THAN -> "is less than";
                          case LESS_THAN_OR_EQUAL -> "is less than or equal to";
                        }
                        + " the configured value")
            .collect(java.util.stream.Collectors.joining("; "));
    String remaining = conditions.size() > 5 ? "; and " + (conditions.size() - 5) + " more" : "";
    return "Matched "
        + conditions.size()
        + (conditions.size() == 1 ? " condition: " : " conditions: ")
        + details
        + remaining;
  }
}

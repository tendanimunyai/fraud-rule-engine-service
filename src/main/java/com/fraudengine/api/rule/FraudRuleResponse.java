package com.fraudengine.api.rule;

import com.fraudengine.domain.rule.ComparisonOperator;
import com.fraudengine.domain.rule.RuleField;
import com.fraudengine.persistence.rule.RuleDefinitionEntity;
import java.util.List;
import java.util.UUID;

/** Represents a configured rule for API clients and for historical definition snapshots. */
public record FraudRuleResponse(
    UUID id, String code, String name, boolean active, List<RuleConditionResponse> conditions) {
  public static FraudRuleResponse from(RuleDefinitionEntity rule) {
    return new FraudRuleResponse(
        rule.getId(),
        rule.getCode(),
        rule.getName(),
        rule.isActive(),
        rule.getConditions().stream()
            .map(
                c ->
                    new RuleConditionResponse(
                        c.getPosition(),
                        c.getField(),
                        c.getAttributeKey(),
                        c.getOperator(),
                        c.getComparisonValue()))
            .toList());
  }

  /** Describes a persisted comparison in the order used for evaluation. */
  public record RuleConditionResponse(
      int position,
      RuleField field,
      String attributeKey,
      ComparisonOperator operator,
      String comparisonValue) {}
}

package com.example.fraud.api.rule;

import com.example.fraud.domain.rule.ComparisonOperator;
import com.example.fraud.domain.rule.RuleField;
import com.example.fraud.persistence.rule.RuleConditionEntity;
import com.example.fraud.persistence.rule.RuleDefinitionEntity;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.UUID;

/**
 *
 * @param id
 * @param code
 * @param name
 * @param reasonTemplate
 * @param active
 * @param conditions
 */
public record FraudRuleResponse(
    UUID id,
    String code,
    String name,
    String reasonTemplate,
    boolean active,
    List<RuleConditionResponse> conditions) {

  public static FraudRuleResponse from(RuleDefinitionEntity rule) {
    return new FraudRuleResponse(
        rule.getId(),
        rule.getCode(),
        rule.getName(),
        rule.getReasonTemplate(),
        rule.isActive(),
        rule.getConditions().stream()
            .map(this::getRuleConditionResponse)
            .toList());
  }

  private static @NonNull RuleConditionResponse getRuleConditionResponse(RuleConditionEntity c) {
    return new RuleConditionResponse(
            c.getPosition(),
            c.getField(),
            c.getAttributeKey(),
            c.getOperator(),
            c.getComparisonValue());
  }

  public record RuleConditionResponse(
      int position,
      RuleField field,
      String attributeKey,
      ComparisonOperator operator,
      String comparisonValue) {}
}

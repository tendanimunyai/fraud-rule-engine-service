package com.example.fraud.application.service;

import com.example.fraud.api.rule.FraudRuleRequest;
import com.example.fraud.application.exception.InvalidRuleException;
import com.example.fraud.domain.rule.ComparisonOperator;
import com.example.fraud.domain.rule.RuleField;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Validates that a rule can be evaluated safely by the supported rule engine. */
@Component
public class RuleDefinitionValidator {
  public void validate(FraudRuleRequest request) {
    Set<Integer> positions = new HashSet<>();
    request
        .conditions()
        .forEach(
            condition -> {
              if (!positions.add(condition.position()))
                throw new InvalidRuleException("Each condition position must be unique");
              boolean numericOperator =
                  switch (condition.operator()) {
                    case GREATER_THAN, GREATER_THAN_OR_EQUAL, LESS_THAN, LESS_THAN_OR_EQUAL -> true;
                    default -> false;
                  };
              // Numeric comparisons only make sense for amount and numeric dynamic attributes.
              if (numericOperator
                  && condition.field() != RuleField.AMOUNT
                  && condition.field() != RuleField.ATTRIBUTE) {
                throw new InvalidRuleException(
                    "Numeric operators can only be used with AMOUNT or ATTRIBUTE");
              }
              if (condition.field() == RuleField.ATTRIBUTE
                  && (condition.attributeKey() == null || condition.attributeKey().isBlank())) {
                throw new InvalidRuleException("ATTRIBUTE conditions require an attributeKey");
              }
              if (condition.field() != RuleField.ATTRIBUTE
                  && condition.attributeKey() != null
                  && !condition.attributeKey().isBlank()) {
                throw new InvalidRuleException("attributeKey can only be used with ATTRIBUTE");
              }
              if (!numericOperator
                  && condition.field() == RuleField.AMOUNT
                  && condition.operator() == ComparisonOperator.CONTAINS) {
                throw new InvalidRuleException("CONTAINS cannot be used with AMOUNT");
              }
              if ((condition.field() == RuleField.AMOUNT
                      || condition.field() == RuleField.ATTRIBUTE)
                  && numericOperator) {
                validateNumericValue(condition.comparisonValue());
              }
            });
  }

  private void validateNumericValue(String value) {
    try {
      new BigDecimal(value);
    } catch (NumberFormatException ex) {
      throw new InvalidRuleException("AMOUNT comparison value must be numeric");
    }
  }
}

package com.fraudengine.application.service;

import com.fraudengine.api.rule.FraudRuleRequest;
import com.fraudengine.application.exception.InvalidRuleException;
import com.fraudengine.domain.rule.ComparisonOperator;
import com.fraudengine.domain.rule.RuleField;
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
              boolean numericOperator = condition.operator().isNumeric();
              // Numeric comparisons only make sense for amount and numeric dynamic attributes.
              if (numericOperator
                  && condition.field() != RuleField.AMOUNT
                  && condition.field() != RuleField.CUSTOMER_PREVIOUS_TRANSACTION_COUNT
                  && condition.field() != RuleField.ATTRIBUTE) {
                throw new InvalidRuleException(
                    "Numeric operators can only be used with AMOUNT, CUSTOMER_PREVIOUS_TRANSACTION_COUNT or ATTRIBUTE");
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
                  && (condition.field() == RuleField.AMOUNT
                      || condition.field() == RuleField.CUSTOMER_PREVIOUS_TRANSACTION_COUNT)
                  && condition.operator() == ComparisonOperator.CONTAINS) {
                throw new InvalidRuleException(
                    "CONTAINS cannot be used with numeric transaction fields");
              }
              if (numericOperator) {
                validateNumericValue(condition.comparisonValue());
              }
            });
  }

  private void validateNumericValue(String value) {
    try {
      new BigDecimal(value);
    } catch (NumberFormatException ex) {
      throw new InvalidRuleException("Numeric comparison value must be numeric");
    }
  }
}

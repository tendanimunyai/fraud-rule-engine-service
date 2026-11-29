package com.example.fraud.application.rule.condition;

import com.example.fraud.application.rule.field.TransactionFieldResolver;
import com.example.fraud.domain.transaction.TransactionEvent;
import com.example.fraud.persistence.rule.RuleConditionEntity;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Implements supported comparison-operator semantics. */
@Component
@RequiredArgsConstructor
public class DefaultRuleConditionMatcher implements RuleConditionMatcher {
  private final TransactionFieldResolver fieldResolver;

  @Override
  public boolean matches(RuleConditionEntity condition, TransactionEvent event) {
    // A missing optional value (for example an absent dynamic attribute) cannot satisfy a rule.
    return fieldResolver
        .resolve(condition.getField(), condition.getAttributeKey(), event)
        .map(actual -> compare(actual, condition))
        .orElse(false);
  }

  private boolean compare(String actual, RuleConditionEntity condition) {
    // IN stores a comma-separated set; numeric operators compare decimal values, not strings.
    return switch (condition.getOperator()) {
      case EQUALS -> actual.equalsIgnoreCase(condition.getComparisonValue());
      case IN ->
          Arrays.stream(condition.getComparisonValue().split(","))
              .map(String::trim)
              .anyMatch(candidate -> actual.equalsIgnoreCase(candidate));
      case CONTAINS ->
          actual
              .toLowerCase(Locale.ROOT)
              .contains(condition.getComparisonValue().toLowerCase(Locale.ROOT));
      case GREATER_THAN -> number(actual).compareTo(number(condition.getComparisonValue())) > 0;
      case GREATER_THAN_OR_EQUAL ->
          number(actual).compareTo(number(condition.getComparisonValue())) >= 0;
      case LESS_THAN -> number(actual).compareTo(number(condition.getComparisonValue())) < 0;
      case LESS_THAN_OR_EQUAL ->
          number(actual).compareTo(number(condition.getComparisonValue())) <= 0;
    };
  }

  private BigDecimal number(String value) {
    try {
      return new BigDecimal(value);
    } catch (NumberFormatException ex) {
      throw new IllegalArgumentException(
          "Numeric rule condition has an invalid comparison value: " + value, ex);
    }
  }
}

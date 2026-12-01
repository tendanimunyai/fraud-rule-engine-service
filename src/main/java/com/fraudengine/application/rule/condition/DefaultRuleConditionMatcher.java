package com.fraudengine.application.rule.condition;

import com.fraudengine.application.rule.field.TransactionFieldResolver;
import com.fraudengine.domain.transaction.TransactionEvent;
import com.fraudengine.persistence.rule.RuleConditionEntity;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.IntPredicate;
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
    // IN stores a comma-separated set; string comparisons ignore case.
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
      case GREATER_THAN ->
          compareNumbers(actual, condition.getComparisonValue(), comparison -> comparison > 0);
      case GREATER_THAN_OR_EQUAL ->
          compareNumbers(actual, condition.getComparisonValue(), comparison -> comparison >= 0);
      case LESS_THAN ->
          compareNumbers(actual, condition.getComparisonValue(), comparison -> comparison < 0);
      case LESS_THAN_OR_EQUAL ->
          compareNumbers(actual, condition.getComparisonValue(), comparison -> comparison <= 0);
    };
  }

  private boolean compareNumbers(String actual, String expected, IntPredicate matchesComparison) {
    BigDecimal actualNumber;
    try {
      actualNumber = new BigDecimal(actual);
    } catch (NumberFormatException ex) {
      // Dynamic attributes are strings, so an event may contain a nonnumeric value.
      return false;
    }
    return matchesComparison.test(actualNumber.compareTo(parseComparisonValue(expected)));
  }

  private BigDecimal parseComparisonValue(String value) {
    try {
      return new BigDecimal(value);
    } catch (NumberFormatException ex) {
      throw new IllegalArgumentException(
          "Numeric rule condition has an invalid comparison value: " + value, ex);
    }
  }
}

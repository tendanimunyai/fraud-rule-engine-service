package com.fraudengine.application.rule.condition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fraudengine.application.rule.field.TransactionFieldResolver;
import com.fraudengine.domain.rule.ComparisonOperator;
import com.fraudengine.domain.rule.RuleField;
import com.fraudengine.domain.transaction.TransactionCategory;
import com.fraudengine.domain.transaction.TransactionEvent;
import com.fraudengine.persistence.rule.RuleConditionEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Exercises comparison semantics for transaction fields and dynamic attributes. */
class RuleConditionMatcherTest {
  private final DefaultRuleConditionMatcher matcher =
      new DefaultRuleConditionMatcher(new TransactionFieldResolver());
  private final TransactionEvent event =
      new TransactionEvent(
          UUID.randomUUID(),
          "pay",
          "customer",
          TransactionCategory.CARD_PAYMENT,
          new BigDecimal("10.00"),
          "ZAR",
          "Example Merchant",
          "ZA",
          Instant.parse("2020-01-01T00:00:00Z"),
          Map.of("score", "82", "invalid", "unknown"));

  static Stream<Arguments> comparisons() {
    return Stream.of(
        Arguments.of(RuleField.COUNTRY_CODE, ComparisonOperator.EQUALS, "za", true),
        Arguments.of(RuleField.COUNTRY_CODE, ComparisonOperator.EQUALS, "US", false),
        Arguments.of(RuleField.COUNTRY_CODE, ComparisonOperator.IN, "US, za", true),
        Arguments.of(RuleField.COUNTRY_CODE, ComparisonOperator.IN, "US, GB", false),
        Arguments.of(RuleField.MERCHANT_NAME, ComparisonOperator.CONTAINS, "MERCHANT", true),
        Arguments.of(RuleField.MERCHANT_NAME, ComparisonOperator.CONTAINS, "unknown", false),
        Arguments.of(RuleField.AMOUNT, ComparisonOperator.GREATER_THAN, "9.99", true),
        Arguments.of(RuleField.AMOUNT, ComparisonOperator.GREATER_THAN, "10", false),
        Arguments.of(RuleField.AMOUNT, ComparisonOperator.GREATER_THAN_OR_EQUAL, "10", true),
        Arguments.of(RuleField.AMOUNT, ComparisonOperator.GREATER_THAN_OR_EQUAL, "11", false),
        Arguments.of(RuleField.AMOUNT, ComparisonOperator.LESS_THAN, "10.01", true),
        Arguments.of(RuleField.AMOUNT, ComparisonOperator.LESS_THAN, "10", false),
        Arguments.of(RuleField.AMOUNT, ComparisonOperator.LESS_THAN_OR_EQUAL, "10", true),
        Arguments.of(RuleField.AMOUNT, ComparisonOperator.LESS_THAN_OR_EQUAL, "9", false),
        Arguments.of(RuleField.CATEGORY, ComparisonOperator.EQUALS, "CARD_PAYMENT", true),
        Arguments.of(RuleField.CURRENCY, ComparisonOperator.EQUALS, "ZAR", true),
        Arguments.of(RuleField.CUSTOMER_ID, ComparisonOperator.EQUALS, "customer", true));
  }

  @ParameterizedTest
  @MethodSource("comparisons")
  void compares_fields(
      RuleField field, ComparisonOperator operator, String expected, boolean matches) {
    assertThat(
            matcher.matches(
                new RuleConditionEntity(UUID.randomUUID(), 0, field, operator, expected), event))
        .isEqualTo(matches);
  }

  @Test
  void handles_missing_nonnumeric_and_numeric_attributes() {
    assertThat(attribute("missing", ComparisonOperator.EQUALS, "x")).isFalse();
    assertThat(attribute("invalid", ComparisonOperator.GREATER_THAN, "10")).isFalse();
    assertThat(attribute("score", ComparisonOperator.GREATER_THAN_OR_EQUAL, "82")).isTrue();
  }

  @Test
  void rejects_an_invalid_numeric_rule_value() {
    var condition =
        new RuleConditionEntity(
            UUID.randomUUID(),
            0,
            RuleField.AMOUNT,
            ComparisonOperator.GREATER_THAN,
            "not-a-number");
    assertThatThrownBy(() -> matcher.matches(condition, event))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("invalid comparison value: not-a-number")
        .hasCauseInstanceOf(NumberFormatException.class);
  }

  private boolean attribute(String key, ComparisonOperator operator, String value) {
    return matcher.matches(
        new RuleConditionEntity(UUID.randomUUID(), 0, RuleField.ATTRIBUTE, key, operator, value),
        event);
  }
}

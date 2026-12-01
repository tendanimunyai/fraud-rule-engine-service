package com.fraudengine.application.rule.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraudengine.application.rule.condition.RuleConditionMatcher;
import com.fraudengine.domain.rule.ComparisonOperator;
import com.fraudengine.domain.rule.RuleField;
import com.fraudengine.domain.transaction.TransactionCategory;
import com.fraudengine.domain.transaction.TransactionEvent;
import com.fraudengine.persistence.rule.RuleConditionEntity;
import com.fraudengine.persistence.rule.RuleDefinitionEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Checks condition matching, generated reasons and definition snapshots for individual rules. */
class RuleDefinitionEvaluatorTest {
  private final RuleConditionMatcher matcher = mock(RuleConditionMatcher.class);
  private final ObjectMapper objectMapper = new ObjectMapper();
  private final TransactionEvent event =
      new TransactionEvent(
          UUID.randomUUID(),
          "payment",
          "customer",
          TransactionCategory.CARD_PAYMENT,
          new BigDecimal("100.00"),
          "ZAR",
          null,
          "ZA",
          Instant.parse("2020-01-01T00:00:00Z"),
          Map.of());
  private final RuleDefinitionEntity rule =
      new RuleDefinitionEntity(UUID.randomUUID(), "TEST_RULE", "Test rule", true, Instant.EPOCH);

  @Test
  void triggers_only_when_all_conditions_match_and_includes_definition_snapshot() throws Exception {
    var first = condition(0, RuleField.CATEGORY, "CARD_PAYMENT");
    var second = condition(1, RuleField.CURRENCY, "ZAR");
    rule.addCondition(first);
    rule.addCondition(second);
    when(matcher.matches(first, event)).thenReturn(true);
    when(matcher.matches(second, event)).thenReturn(true);

    var result = new RuleDefinitionEvaluator(matcher, objectMapper).evaluate(rule, event);

    assertThat(result.ruleCode()).isEqualTo("TEST_RULE");
    assertThat(result.triggered()).isTrue();
    assertThat(result.reason())
        .isEqualTo(
            "Matched 2 conditions: category equals the configured value; currency equals the configured value");
    var snapshot = objectMapper.readTree(result.ruleSnapshot());
    assertThat(snapshot.get("code").asText()).isEqualTo("TEST_RULE");
    assertThat(snapshot.get("conditions")).hasSize(2);
  }

  @Test
  void generates_bounded_reasons_without_exposing_attribute_values_for_all_operators() {
    var matcherForTest = mock(RuleConditionMatcher.class);
    when(matcherForTest.matches(any(), any())).thenReturn(true);
    var operators = ComparisonOperator.values();
    for (int i = 0; i < operators.length; i++) {
      rule.addCondition(
          new RuleConditionEntity(
              UUID.randomUUID(),
              i,
              RuleField.ATTRIBUTE,
              "private-key",
              operators[i],
              "private-value"));
    }
    var result = new RuleDefinitionEvaluator(matcherForTest, objectMapper).evaluate(rule, event);
    assertThat(result.reason())
        .startsWith("Matched " + operators.length + " conditions:")
        .contains("and " + (operators.length - 5) + " more")
        .doesNotContain("private-key", "private-value")
        .hasSizeLessThanOrEqualTo(500);
    for (ComparisonOperator operator : operators) {
      var single =
          new RuleDefinitionEntity(UUID.randomUUID(), "SINGLE", "Single", true, Instant.EPOCH);
      single.addCondition(
          new RuleConditionEntity(
              UUID.randomUUID(), 0, RuleField.ATTRIBUTE, "private-key", operator, "private-value"));
      assertThat(
              new RuleDefinitionEvaluator(matcherForTest, objectMapper)
                  .evaluate(single, event)
                  .reason())
          .startsWith("Matched 1 condition: attribute ")
          .doesNotContain("private-key", "private-value");
    }
  }

  @Test
  void does_not_trigger_when_a_condition_fails() {
    var first = condition(0, RuleField.CATEGORY, "TRANSFER");
    var second = condition(1, RuleField.CURRENCY, "ZAR");
    rule.addCondition(first);
    rule.addCondition(second);
    when(matcher.matches(first, event)).thenReturn(false);

    var result = new RuleDefinitionEvaluator(matcher, objectMapper).evaluate(rule, event);

    assertThat(result.triggered()).isFalse();
    assertThat(result.reason()).isNull();
    assertThat(result.ruleSnapshot()).contains("TEST_RULE");
    verify(matcher).matches(first, event);
    verifyNoMoreInteractions(matcher);
  }

  @Test
  void fails_the_assessment_if_the_rule_snapshot_cannot_be_serialized() throws Exception {
    var condition = condition(0, RuleField.CURRENCY, "ZAR");
    rule.addCondition(condition);
    when(matcher.matches(condition, event)).thenReturn(true);
    ObjectMapper failingMapper = mock(ObjectMapper.class);
    JsonProcessingException failure = new JsonProcessingException("snapshot failed") {};
    when(failingMapper.writeValueAsString(any())).thenThrow(failure);

    assertThatThrownBy(
            () -> new RuleDefinitionEvaluator(matcher, failingMapper).evaluate(rule, event))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Could not record the evaluated rule")
        .hasCause(failure);
  }

  private RuleConditionEntity condition(int position, RuleField field, String value) {
    return new RuleConditionEntity(
        UUID.randomUUID(), position, field, ComparisonOperator.EQUALS, value);
  }
}

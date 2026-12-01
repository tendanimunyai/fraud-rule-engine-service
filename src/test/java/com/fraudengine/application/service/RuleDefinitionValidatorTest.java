package com.fraudengine.application.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fraudengine.api.rule.FraudRuleRequest;
import com.fraudengine.api.rule.FraudRuleRequest.RuleConditionRequest;
import com.fraudengine.application.exception.InvalidRuleException;
import com.fraudengine.domain.rule.ComparisonOperator;
import com.fraudengine.domain.rule.RuleField;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Exercises the constraints on rule fields, operators and comparison values. */
class RuleDefinitionValidatorTest {
  private final RuleDefinitionValidator validator = new RuleDefinitionValidator();

  @Test
  void rejects_invalid_field_operator_and_attribute_combinations() {
    invalid(condition(0, RuleField.COUNTRY_CODE, null, ComparisonOperator.GREATER_THAN, "10"));
    invalid(condition(0, RuleField.ATTRIBUTE, null, ComparisonOperator.EQUALS, "x"));
    invalid(condition(0, RuleField.CURRENCY, "key", ComparisonOperator.EQUALS, "x"));
    invalid(condition(0, RuleField.AMOUNT, null, ComparisonOperator.CONTAINS, "1"));
    invalid(
        condition(0, RuleField.ATTRIBUTE, "score", ComparisonOperator.LESS_THAN, "not-a-number"));
  }

  @Test
  void rejects_duplicate_positions_and_accepts_valid_conditions() {
    var one = condition(0, RuleField.AMOUNT, null, ComparisonOperator.GREATER_THAN, "5");
    assertThatThrownBy(() -> validator.validate(rule(List.of(one, one))))
        .isInstanceOf(InvalidRuleException.class);
    assertThatCode(
            () ->
                validator.validate(
                    rule(
                        List.of(
                            one,
                            condition(
                                1,
                                RuleField.ATTRIBUTE,
                                "score",
                                ComparisonOperator.LESS_THAN,
                                "80")))))
        .doesNotThrowAnyException();
  }

  private void invalid(RuleConditionRequest condition) {
    assertThatThrownBy(() -> validator.validate(rule(List.of(condition))))
        .isInstanceOf(InvalidRuleException.class);
  }

  private FraudRuleRequest rule(List<RuleConditionRequest> conditions) {
    return new FraudRuleRequest("RULE", "Rule", true, conditions);
  }

  private RuleConditionRequest condition(
      int position, RuleField field, String key, ComparisonOperator operator, String value) {
    return new RuleConditionRequest(position, field, key, operator, value);
  }
}

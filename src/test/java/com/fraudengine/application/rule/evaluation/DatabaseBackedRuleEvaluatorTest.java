package com.fraudengine.application.rule.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import com.fraudengine.application.rule.condition.DefaultRuleConditionMatcher;
import com.fraudengine.application.rule.condition.RuleConditionMatcher;
import com.fraudengine.application.rule.field.TransactionFieldResolver;
import com.fraudengine.domain.assessment.FraudAssessment;
import com.fraudengine.domain.rule.ComparisonOperator;
import com.fraudengine.domain.rule.RuleEvaluation;
import com.fraudengine.domain.rule.RuleField;
import com.fraudengine.domain.transaction.TransactionCategory;
import com.fraudengine.domain.transaction.TransactionEvent;
import com.fraudengine.persistence.rule.RuleConditionEntity;
import com.fraudengine.persistence.rule.RuleDefinitionEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Verifies that stored rule definitions drive assessment decisions. */
class DatabaseBackedRuleEvaluatorTest {
  @Test
  void evaluates_database_rule_with_all_conditions_without_code_changes() {
    RuleDefinitionEntity rule =
        new RuleDefinitionEntity(
            UUID.randomUUID(), "ONLINE_HIGH_VALUE", "Online high value", true, Instant.now());
    rule.addCondition(
        new RuleConditionEntity(
            UUID.randomUUID(), 0, RuleField.CATEGORY, ComparisonOperator.EQUALS, "CARD_PAYMENT"));
    rule.addCondition(
        new RuleConditionEntity(
            UUID.randomUUID(),
            1,
            RuleField.AMOUNT,
            ComparisonOperator.GREATER_THAN_OR_EQUAL,
            "5000"));
    RuleConditionMatcher matcher = new DefaultRuleConditionMatcher(new TransactionFieldResolver());
    RuleDefinitionEvaluator definitionEvaluator =
        new RuleDefinitionEvaluator(matcher, new com.fasterxml.jackson.databind.ObjectMapper());
    DatabaseBackedRuleEvaluator evaluator =
        new DatabaseBackedRuleEvaluator(() -> List.of(rule), definitionEvaluator);

    FraudAssessment assessment = evaluator.assess(event(new BigDecimal("6000")));

    assertThat(assessment.flagged()).isTrue();
    assertThat(assessment.evaluations())
        .singleElement()
        .satisfies(
            result -> {
              assertThat(result.ruleCode()).isEqualTo("ONLINE_HIGH_VALUE");
              assertThat(result.triggered()).isTrue();
            });
  }

  @Test
  void evaluates_a_new_event_attribute_without_a_code_change() {
    RuleDefinitionEntity rule =
        new RuleDefinitionEntity(
            UUID.randomUUID(), "HIGH_DEVICE_RISK", "High device risk", true, Instant.now());
    rule.addCondition(
        new RuleConditionEntity(
            UUID.randomUUID(),
            0,
            RuleField.ATTRIBUTE,
            "deviceRiskScore",
            ComparisonOperator.GREATER_THAN_OR_EQUAL,
            "80"));
    RuleConditionMatcher matcher = new DefaultRuleConditionMatcher(new TransactionFieldResolver());
    DatabaseBackedRuleEvaluator evaluator =
        new DatabaseBackedRuleEvaluator(
            () -> List.of(rule),
            new RuleDefinitionEvaluator(
                matcher, new com.fasterxml.jackson.databind.ObjectMapper()));

    FraudAssessment assessment = evaluator.assess(event(new BigDecimal("100")));

    assertThat(assessment.flagged()).isTrue();
    assertThat(assessment.evaluations())
        .singleElement()
        .extracting(RuleEvaluation::ruleCode)
        .isEqualTo("HIGH_DEVICE_RISK");
  }

  private TransactionEvent event(BigDecimal amount) {
    return new TransactionEvent(
        UUID.randomUUID(),
        "payment-1",
        "customer-1",
        TransactionCategory.CARD_PAYMENT,
        amount,
        "ZAR",
        "Merchant",
        "ZA",
        Instant.parse("2026-11-29T10:00:00Z"),
        Map.of("deviceRiskScore", "82"));
  }
}

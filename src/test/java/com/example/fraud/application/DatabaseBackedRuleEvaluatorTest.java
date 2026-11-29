package com.example.fraud.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fraud.application.rule.condition.DefaultRuleConditionMatcher;
import com.example.fraud.application.rule.condition.RuleConditionMatcher;
import com.example.fraud.application.rule.evaluation.DatabaseBackedRuleEvaluator;
import com.example.fraud.application.rule.evaluation.RuleDefinitionEvaluator;
import com.example.fraud.application.rule.field.TransactionFieldResolver;
import com.example.fraud.domain.assessment.FraudAssessment;
import com.example.fraud.domain.rule.ComparisonOperator;
import com.example.fraud.domain.rule.RuleEvaluation;
import com.example.fraud.domain.rule.RuleField;
import com.example.fraud.domain.transaction.TransactionCategory;
import com.example.fraud.domain.transaction.TransactionEvent;
import com.example.fraud.persistence.rule.RuleConditionEntity;
import com.example.fraud.persistence.rule.RuleDefinitionEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DatabaseBackedRuleEvaluatorTest {
  @Test
  void evaluates_database_rule_with_all_conditions_without_code_changes() {
    RuleDefinitionEntity rule =
        new RuleDefinitionEntity(
            UUID.randomUUID(),
            "ONLINE_HIGH_VALUE",
            "Online high value",
            "Large online purchase",
            true,
            Instant.now());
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
    RuleDefinitionEvaluator definitionEvaluator = new RuleDefinitionEvaluator(matcher);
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
            UUID.randomUUID(),
            "HIGH_DEVICE_RISK",
            "High device risk",
            "Device risk score exceeded threshold",
            true,
            Instant.now());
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
        new DatabaseBackedRuleEvaluator(() -> List.of(rule), new RuleDefinitionEvaluator(matcher));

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

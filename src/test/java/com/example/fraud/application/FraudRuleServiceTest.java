package com.example.fraud.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.example.fraud.api.rule.FraudRuleRequest;
import com.example.fraud.application.exception.InvalidRuleException;
import com.example.fraud.application.service.FraudRuleService;
import com.example.fraud.application.service.RuleDefinitionValidator;
import com.example.fraud.domain.rule.ComparisonOperator;
import com.example.fraud.domain.rule.RuleField;
import com.example.fraud.persistence.rule.RuleDefinitionEntity;
import com.example.fraud.persistence.rule.RuleDefinitionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class FraudRuleServiceTest {
  @Mock RuleDefinitionRepository repository;
  private FraudRuleService service;

  @BeforeEach
  void setUp() {
    service =
        new FraudRuleService(
            repository,
            Clock.fixed(Instant.parse("2026-11-29T12:00:00Z"), ZoneOffset.UTC),
            new RuleDefinitionValidator());
  }

  @Test
  void stores_a_valid_rule_definition_for_immediate_evaluation() {
    when(repository.existsByCode("ONLINE_HIGH_VALUE")).thenReturn(false);
    when(repository.saveAndFlush(any(RuleDefinitionEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    var result =
        service.create(rule(RuleField.AMOUNT, ComparisonOperator.GREATER_THAN_OR_EQUAL, "5000"));

    assertThat(result.code()).isEqualTo("ONLINE_HIGH_VALUE");
    assertThat(result.conditions())
        .singleElement()
        .satisfies(condition -> assertThat(condition.comparisonValue()).isEqualTo("5000"));
    verify(repository).saveAndFlush(any(RuleDefinitionEntity.class));
  }

  @Test
  void rejects_an_invalid_field_operator_combination_before_persisting() {
    assertThatThrownBy(
            () ->
                service.create(rule(RuleField.COUNTRY_CODE, ComparisonOperator.GREATER_THAN, "10")))
        .isInstanceOf(InvalidRuleException.class);
    verify(repository, never()).saveAndFlush(any());
  }

  @Test
  void rejects_a_concurrent_duplicate_rule_code() {
    when(repository.existsByCode("ONLINE_HIGH_VALUE")).thenReturn(false);
    when(repository.saveAndFlush(any(RuleDefinitionEntity.class)))
        .thenThrow(new DataIntegrityViolationException("unique rule code"));

    assertThatThrownBy(
            () ->
                service.create(
                    rule(RuleField.AMOUNT, ComparisonOperator.GREATER_THAN_OR_EQUAL, "5000")))
        .isInstanceOf(com.example.fraud.application.exception.DuplicateRuleException.class);
  }

  private FraudRuleRequest rule(RuleField field, ComparisonOperator operator, String value) {
    return new FraudRuleRequest(
        "ONLINE_HIGH_VALUE",
        "Online high value",
        "Large online purchase",
        true,
        List.of(new FraudRuleRequest.RuleConditionRequest(0, field, null, operator, value)));
  }
}

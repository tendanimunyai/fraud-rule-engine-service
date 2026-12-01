package com.fraudengine.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.fraudengine.api.rule.FraudRuleRequest;
import com.fraudengine.application.exception.InvalidRuleException;
import com.fraudengine.domain.rule.ComparisonOperator;
import com.fraudengine.domain.rule.RuleField;
import com.fraudengine.persistence.rule.RuleDefinitionEntity;
import com.fraudengine.persistence.rule.RuleDefinitionRepository;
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

/** Checks rule creation, validation and audit failure handling. */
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
            new RuleDefinitionValidator(),
            mock(com.fraudengine.persistence.rule.RuleAuditRepository.class),
            new com.fasterxml.jackson.databind.ObjectMapper());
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
        .thenThrow(
            new DataIntegrityViolationException(
                "unique rule code",
                new org.hibernate.exception.ConstraintViolationException(
                    "duplicate",
                    new java.sql.SQLException("duplicate", "23505"),
                    "fraud_rule_code_key")));

    assertThatThrownBy(
            () ->
                service.create(
                    rule(RuleField.AMOUNT, ComparisonOperator.GREATER_THAN_OR_EQUAL, "5000")))
        .isInstanceOf(com.fraudengine.application.exception.DuplicateRuleException.class);
  }

  @Test
  void propagates_unrelated_integrity_violations_instead_of_reporting_a_duplicate() {
    var failure = new DataIntegrityViolationException("unrelated constraint");
    when(repository.saveAndFlush(any(RuleDefinitionEntity.class))).thenThrow(failure);

    assertThatThrownBy(
            () -> service.create(rule(RuleField.AMOUNT, ComparisonOperator.GREATER_THAN, "5000")))
        .isSameAs(failure);
  }

  @Test
  void fails_rule_creation_if_the_audit_snapshot_cannot_be_serialized() throws Exception {
    var mapper = mock(com.fasterxml.jackson.databind.ObjectMapper.class);
    var auditRepository = mock(com.fraudengine.persistence.rule.RuleAuditRepository.class);
    var failure = new com.fasterxml.jackson.core.JsonProcessingException("serialization failed") {};
    when(mapper.writeValueAsString(any())).thenThrow(failure);
    when(repository.saveAndFlush(any(RuleDefinitionEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    var serviceWithFailingMapper =
        new FraudRuleService(
            repository, Clock.systemUTC(), new RuleDefinitionValidator(), auditRepository, mapper);

    assertThatThrownBy(
            () ->
                serviceWithFailingMapper.create(
                    rule(RuleField.AMOUNT, ComparisonOperator.GREATER_THAN, "5000")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Could not record rule change")
        .hasCause(failure);
    verifyNoInteractions(auditRepository);
  }

  private FraudRuleRequest rule(RuleField field, ComparisonOperator operator, String value) {
    return new FraudRuleRequest(
        "ONLINE_HIGH_VALUE",
        "Online high value",
        true,
        List.of(new FraudRuleRequest.RuleConditionRequest(0, field, null, operator, value)));
  }
}

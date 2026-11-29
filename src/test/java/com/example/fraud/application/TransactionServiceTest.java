package com.example.fraud.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.example.fraud.api.transaction.TransactionRequest;
import com.example.fraud.application.exception.DuplicateTransactionException;
import com.example.fraud.application.rule.evaluation.RuleEvaluator;
import com.example.fraud.application.service.TransactionService;
import com.example.fraud.domain.assessment.FraudAssessment;
import com.example.fraud.domain.rule.RuleEvaluation;
import com.example.fraud.domain.transaction.TransactionCategory;
import com.example.fraud.persistence.transaction.TransactionEntity;
import com.example.fraud.persistence.transaction.TransactionRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {
  @Mock TransactionRepository repository;
  private final Clock clock = Clock.fixed(Instant.parse("2026-11-29T12:00:00Z"), ZoneOffset.UTC);

  @Test
  void persists_each_rule_decision_and_audit_trail_when_event_is_flagged() {
    when(repository.saveAndFlush(any(TransactionEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    TransactionService service = new TransactionService(repository, flaggedEvaluator(), clock);

    var result = service.process(request("2500.00", TransactionCategory.CASH_WITHDRAWAL, "IR"));

    assertThat(result.fraudFlag()).isTrue();
    assertThat(result.ruleEvaluations()).hasSize(3);
    assertThat(result.ruleEvaluations())
        .filteredOn(e -> e.ruleCode().equals("HIGH_RISK_COUNTRY"))
        .allMatch(e -> e.triggered());
    assertThat(result.ruleEvaluations())
        .filteredOn(e -> e.ruleCode().equals("LARGE_CASH_WITHDRAWAL"))
        .allMatch(e -> e.triggered());
    assertThat(result.auditTrail())
        .extracting(a -> a.action())
        .containsExactly("RECEIVED", "EVALUATED");
    verify(repository).saveAndFlush(any(TransactionEntity.class));
  }

  @Test
  void rejects_replayed_external_transaction_before_evaluation() {
    when(repository.existsByExternalTransactionId("payment-1")).thenReturn(true);
    TransactionService service = new TransactionService(repository, flaggedEvaluator(), clock);

    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> service.process(request("10.00", TransactionCategory.CARD_PAYMENT, "ZA")))
        .isInstanceOf(DuplicateTransactionException.class);
    verify(repository, never()).saveAndFlush(any());
  }

  @Test
  void rejects_a_concurrent_replay_enforced_by_the_database() {
    when(repository.saveAndFlush(any(TransactionEntity.class)))
        .thenThrow(new DataIntegrityViolationException("unique external transaction ID"));
    TransactionService service = new TransactionService(repository, flaggedEvaluator(), clock);

    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> service.process(request("10.00", TransactionCategory.CARD_PAYMENT, "ZA")))
        .isInstanceOf(DuplicateTransactionException.class);
  }

  private TransactionRequest request(String amount, TransactionCategory category, String country) {
    return new TransactionRequest(
        "payment-1",
        "customer-1",
        category,
        new BigDecimal(amount),
        "ZAR",
        "Merchant",
        country,
        Instant.parse("2026-11-29T11:00:00Z"),
        Map.of("deviceRiskScore", "82"));
  }

  private RuleEvaluator flaggedEvaluator() {
    return event ->
        new FraudAssessment(
            true,
            List.of(
                new RuleEvaluation("HIGH_RISK_COUNTRY", true, "High risk country"),
                new RuleEvaluation("LARGE_CASH_WITHDRAWAL", true, "Large cash withdrawal"),
                new RuleEvaluation("HIGH_VALUE", false, null)));
  }
}

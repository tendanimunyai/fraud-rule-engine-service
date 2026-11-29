package com.example.fraud.persistence.transaction;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;

@Entity
@Table(name = "rule_evaluation")
@Getter
public class RuleEvaluationEntity {
  @Id @GeneratedValue private UUID id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "transaction_id", nullable = false)
  private TransactionEntity transaction;

  @Column(name = "rule_code", nullable = false, length = 80)
  private String ruleCode;

  @Column(nullable = false)
  private boolean triggered;

  @Column(length = 500)
  private String reason;

  @Column(name = "evaluated_at", nullable = false)
  private Instant evaluatedAt;

  protected RuleEvaluationEntity() {}

  RuleEvaluationEntity(
      TransactionEntity transaction,
      String ruleCode,
      boolean triggered,
      String reason,
      Instant evaluatedAt) {
    this.transaction = transaction;
    this.ruleCode = ruleCode;
    this.triggered = triggered;
    this.reason = reason;
    this.evaluatedAt = evaluatedAt;
  }
}

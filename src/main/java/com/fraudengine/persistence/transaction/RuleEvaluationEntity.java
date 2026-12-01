package com.fraudengine.persistence.transaction;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;

/**
 * Records one rule's outcome and definition snapshot so later rule edits cannot change the
 * evidence.
 */
@Entity
@Table(name = "rule_evaluation")
@Getter
public class RuleEvaluationEntity {
  @Id @GeneratedValue private UUID id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "assessment_id", nullable = false)
  private AssessmentEntity assessment;

  @Column(name = "rule_code", nullable = false, length = 80)
  private String ruleCode;

  @Column(nullable = false)
  private boolean triggered;

  @Column(length = 500)
  private String reason;

  @Column(name = "rule_snapshot", length = 1000000)
  private String ruleSnapshot;

  @Column(name = "evaluated_at", nullable = false)
  private Instant evaluatedAt;

  protected RuleEvaluationEntity() {}

  RuleEvaluationEntity(
      AssessmentEntity assessment,
      String ruleCode,
      boolean triggered,
      String reason,
      Instant evaluatedAt,
      String ruleSnapshot) {
    this.assessment = assessment;
    this.ruleCode = ruleCode;
    this.triggered = triggered;
    this.reason = reason;
    this.evaluatedAt = evaluatedAt;
    this.ruleSnapshot = ruleSnapshot;
  }
}

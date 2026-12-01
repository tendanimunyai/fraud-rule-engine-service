package com.fraudengine.persistence.transaction;

import com.fraudengine.domain.assessment.PaymentDecision;
import com.fraudengine.domain.assessment.ReviewStatus;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.Getter;

/**
 * One persisted assessment for a transaction. The shared ID enforces the current one-to-one model.
 */
@Entity
@Table(name = "fraud_assessment")
@Getter
public class AssessmentEntity {
  @Id private UUID id;

  @MapsId
  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "id")
  private TransactionEntity transaction;

  @Column(name = "fraud_flag", nullable = false)
  private boolean fraudFlag;

  @Enumerated(EnumType.STRING)
  @Column(name = "payment_decision", length = 20)
  private PaymentDecision paymentDecision;

  @Enumerated(EnumType.STRING)
  @Column(name = "review_status", nullable = false, length = 20)
  private ReviewStatus reviewStatus;

  @Column(name = "assessed_at", nullable = false)
  private Instant assessedAt;

  @Column(name = "original_assessment", length = 1000000)
  private String originalAssessment;

  @OneToMany(mappedBy = "assessment", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<RuleEvaluationEntity> evaluations = new ArrayList<>();

  @OneToMany(mappedBy = "assessment", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<AuditEntity> audits = new ArrayList<>();

  protected AssessmentEntity() {}

  AssessmentEntity(TransactionEntity transaction, boolean fraudFlag, Instant assessedAt) {
    this.transaction = transaction;
    this.fraudFlag = fraudFlag;
    this.paymentDecision = fraudFlag ? PaymentDecision.REVIEW : PaymentDecision.ALLOW;
    this.reviewStatus = fraudFlag ? ReviewStatus.PENDING : ReviewStatus.NOT_REQUIRED;
    this.assessedAt = assessedAt;
  }

  public void recordOriginalAssessment(String snapshot) {
    if (originalAssessment != null)
      throw new IllegalStateException("Original assessment already recorded");
    originalAssessment = java.util.Objects.requireNonNull(snapshot);
  }

  public void completeReview(
      PaymentDecision decision, String reviewer, String reason, Instant now) {
    paymentDecision = decision;
    reviewStatus = ReviewStatus.COMPLETED;
    addAudit(
        "REVIEWED", "Decision=" + decision + "; reviewer=" + reviewer + "; reason=" + reason, now);
  }

  public void addEvaluation(
      String code, boolean triggered, String reason, Instant at, String snapshot) {
    evaluations.add(new RuleEvaluationEntity(this, code, triggered, reason, at, snapshot));
  }

  public void addAudit(String action, String details, Instant at) {
    audits.add(new AuditEntity(this, action, details, at));
  }
}

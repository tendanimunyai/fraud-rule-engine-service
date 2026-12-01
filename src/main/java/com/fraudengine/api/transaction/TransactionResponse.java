package com.fraudengine.api.transaction;

import com.fraudengine.domain.assessment.PaymentDecision;
import com.fraudengine.domain.assessment.ReviewStatus;
import com.fraudengine.domain.transaction.TransactionCategory;
import com.fraudengine.persistence.transaction.AuditEntity;
import com.fraudengine.persistence.transaction.RuleEvaluationEntity;
import com.fraudengine.persistence.transaction.TransactionEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Combines the submitted transaction, assessment decision, evaluated rules and audit trail for API
 * clients.
 */
@Schema(description = "Persisted transaction assessment including immutable audit trail")
public record TransactionResponse(
    UUID id,
    String externalTransactionId,
    String customerId,
    TransactionCategory category,
    BigDecimal amount,
    String currency,
    String merchantName,
    String countryCode,
    Instant occurredAt,
    Map<String, String> attributes,
    boolean fraudFlag,
    PaymentDecision paymentDecision,
    ReviewStatus reviewStatus,
    Instant assessedAt,
    List<RuleEvaluationResponse> ruleEvaluations,
    List<AuditResponse> auditTrail) {
  public static TransactionResponse from(TransactionEntity entity) {
    return new TransactionResponse(
        entity.getId(),
        entity.getExternalTransactionId(),
        entity.getCustomerId(),
        entity.getCategory(),
        entity.getAmount(),
        entity.getCurrency(),
        entity.getMerchantName(),
        entity.getCountryCode(),
        entity.getOccurredAt(),
        entity.getAttributes(),
        entity.getAssessment().isFraudFlag(),
        entity.getAssessment().getPaymentDecision(),
        entity.getAssessment().getReviewStatus(),
        entity.getAssessment().getAssessedAt(),
        entity.getAssessment().getEvaluations().stream().map(RuleEvaluationResponse::from).toList(),
        entity.getAssessment().getAudits().stream().map(AuditResponse::from).toList());
  }

  /** Reports the outcome of one evaluated rule alongside the snapshot used to evaluate it. */
  public record RuleEvaluationResponse(
      String ruleCode, boolean triggered, String reason, Instant evaluatedAt, String ruleSnapshot) {
    static RuleEvaluationResponse from(RuleEvaluationEntity entity) {
      return new RuleEvaluationResponse(
          entity.getRuleCode(),
          entity.isTriggered(),
          entity.getReason(),
          entity.getEvaluatedAt(),
          entity.getRuleSnapshot());
    }
  }

  /** Describes a recorded assessment or review action and when it occurred. */
  public record AuditResponse(String action, String details, Instant createdAt) {
    static AuditResponse from(AuditEntity entity) {
      return new AuditResponse(entity.getAction(), entity.getDetails(), entity.getCreatedAt());
    }
  }
}

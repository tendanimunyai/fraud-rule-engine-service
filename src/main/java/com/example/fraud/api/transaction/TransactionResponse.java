package com.example.fraud.api.transaction;

import com.example.fraud.domain.transaction.TransactionCategory;
import com.example.fraud.persistence.transaction.AuditEntity;
import com.example.fraud.persistence.transaction.RuleEvaluationEntity;
import com.example.fraud.persistence.transaction.TransactionEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
        entity.isFraudFlag(),
        entity.getAssessedAt(),
        entity.getEvaluations().stream().map(RuleEvaluationResponse::from).toList(),
        entity.getAudits().stream().map(AuditResponse::from).toList());
  }

  public record RuleEvaluationResponse(
      String ruleCode, boolean triggered, String reason, Instant evaluatedAt) {
    static RuleEvaluationResponse from(RuleEvaluationEntity entity) {
      return new RuleEvaluationResponse(
          entity.getRuleCode(), entity.isTriggered(), entity.getReason(), entity.getEvaluatedAt());
    }
  }

  public record AuditResponse(String action, String details, Instant createdAt) {
    static AuditResponse from(AuditEntity entity) {
      return new AuditResponse(entity.getAction(), entity.getDetails(), entity.getCreatedAt());
    }
  }
}

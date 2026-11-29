package com.example.fraud.persistence.transaction;

import com.example.fraud.domain.transaction.TransactionCategory;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.Getter;

@Entity
@Table(name = "transaction_event")
@Getter
public class TransactionEntity {
  @Id private UUID id;

  @Column(name = "external_transaction_id", nullable = false, unique = true, length = 100)
  private String externalTransactionId;

  @Column(name = "customer_id", nullable = false, length = 100)
  private String customerId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private TransactionCategory category;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  @Column(nullable = false, length = 3)
  private String currency;

  @Column(name = "merchant_name", length = 200)
  private String merchantName;

  @Column(name = "country_code", nullable = false, length = 2)
  private String countryCode;

  @Column(name = "occurred_at", nullable = false)
  private Instant occurredAt;

  @Column(name = "fraud_flag", nullable = false)
  private boolean fraudFlag;

  @Column(name = "assessed_at", nullable = false)
  private Instant assessedAt;

  @ElementCollection
  // Store arbitrary event keys without adding a database column for every new attribute.
  @CollectionTable(
      name = "transaction_attribute",
      joinColumns = @JoinColumn(name = "transaction_id"))
  @MapKeyColumn(name = "attribute_key", length = 100)
  @Column(name = "attribute_value", nullable = false, length = 1000)
  private Map<String, String> attributes = new java.util.HashMap<>();

  @OneToMany(mappedBy = "transaction", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<RuleEvaluationEntity> evaluations = new ArrayList<>();

  @OneToMany(mappedBy = "transaction", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<AuditEntity> audits = new ArrayList<>();

  protected TransactionEntity() {}

  public TransactionEntity(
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
      Instant assessedAt) {
    this.id = id;
    this.externalTransactionId = externalTransactionId;
    this.customerId = customerId;
    this.category = category;
    this.amount = amount;
    this.currency = currency;
    this.merchantName = merchantName;
    this.countryCode = countryCode;
    this.occurredAt = occurredAt;
    this.attributes.putAll(attributes);
    this.fraudFlag = fraudFlag;
    this.assessedAt = assessedAt;
  }

  public void addEvaluation(
      String ruleCode, boolean triggered, String reason, Instant evaluatedAt) {
    evaluations.add(new RuleEvaluationEntity(this, ruleCode, triggered, reason, evaluatedAt));
  }

  public void addAudit(String action, String details, Instant createdAt) {
    audits.add(new AuditEntity(this, action, details, createdAt));
  }

  public Map<String, String> getAttributes() {
    return Map.copyOf(attributes);
  }
}

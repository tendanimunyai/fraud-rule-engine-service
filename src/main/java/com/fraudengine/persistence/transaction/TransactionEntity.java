package com.fraudengine.persistence.transaction;

import com.fraudengine.domain.transaction.TransactionCategory;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import lombok.Getter;

/** Stores the submitted transaction under a unique external ID and links it to its assessment. */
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

  @OneToOne(
      mappedBy = "transaction",
      cascade = CascadeType.ALL,
      optional = false,
      fetch = FetchType.LAZY)
  private AssessmentEntity assessment;

  @ElementCollection
  // Store arbitrary event keys without adding a database column for every new attribute.
  @CollectionTable(
      name = "transaction_attribute",
      joinColumns = @JoinColumn(name = "transaction_id"))
  @MapKeyColumn(name = "attribute_key", length = 100)
  @Column(name = "attribute_value", nullable = false, length = 1000)
  private Map<String, String> attributes = new java.util.HashMap<>();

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
    this.assessment = new AssessmentEntity(this, fraudFlag, assessedAt);
  }

  public Map<String, String> getAttributes() {
    return Map.copyOf(attributes);
  }
}

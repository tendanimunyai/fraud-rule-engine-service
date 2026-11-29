package com.example.fraud.persistence.transaction;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;

@Entity
@Table(name = "event_audit")
@Getter
public class AuditEntity {
  @Id @GeneratedValue private UUID id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "transaction_id", nullable = false)
  private TransactionEntity transaction;

  @Column(nullable = false, length = 80)
  private String action;

  @Column(nullable = false, length = 1000)
  private String details;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected AuditEntity() {}

  AuditEntity(TransactionEntity transaction, String action, String details, Instant createdAt) {
    this.transaction = transaction;
    this.action = action;
    this.details = details;
    this.createdAt = createdAt;
  }
}

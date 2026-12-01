package com.fraudengine.persistence.rule;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Preserves a rule definition snapshot and change timestamp for each recorded configuration change.
 */
@Entity
@Table(name = "fraud_rule_audit")
public class RuleAuditEntity {
  @Id private UUID id;

  @Column(name = "rule_id", nullable = false)
  private UUID ruleId;

  @Column(nullable = false, length = 20)
  private String action;

  @Column(name = "changed_at", nullable = false)
  private Instant changedAt;

  @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
  @Column(name = "rule_snapshot", nullable = false)
  private String ruleSnapshot;

  protected RuleAuditEntity() {}

  public RuleAuditEntity(
      UUID id, UUID ruleId, String action, Instant changedAt, String ruleSnapshot) {
    this.id = id;
    this.ruleId = ruleId;
    this.action = action;
    this.changedAt = changedAt;
    this.ruleSnapshot = ruleSnapshot;
  }
}

package com.fraudengine.persistence.transaction;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;

/** Records a timestamped step in an assessment, including subsequent review actions. */
@Entity
@Table(name = "assessment_audit")
@Getter
public class AuditEntity {
  @Id @GeneratedValue private UUID id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "assessment_id", nullable = false)
  private AssessmentEntity assessment;

  @Column(nullable = false, length = 80)
  private String action;

  @Column(nullable = false, length = 1000)
  private String details;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected AuditEntity() {}

  AuditEntity(AssessmentEntity assessment, String action, String details, Instant createdAt) {
    this.assessment = assessment;
    this.action = action;
    this.details = details;
    this.createdAt = createdAt;
  }
}
